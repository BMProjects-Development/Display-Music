"""Validate and publish the artifacts built by GitHub Actions."""

import json
import os
from pathlib import Path
import re
import subprocess
import sys
from urllib.error import HTTPError
from urllib.parse import quote, urlencode
from urllib.request import Request, urlopen
from zipfile import BadZipFile, ZipFile


VERSION = re.compile(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*)?")


def metadata(root):
    properties = {}
    for line in (root / "gradle.properties").read_text(encoding="utf-8").splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            properties[key.strip()] = value.strip()
    version = properties.get("mod_version", "")
    mod_id = properties.get("mod_id", "")
    if not VERSION.fullmatch(version):
        raise ValueError("Invalid mod_version in gradle.properties")
    if not re.fullmatch(r"[a-z][a-z0-9_]*", mod_id):
        raise ValueError("Invalid mod_id in gradle.properties")
    notes = root / "changelogs" / f"{version}.md"
    if not notes.is_file() or not notes.read_text(encoding="utf-8").strip():
        raise ValueError(f"Add release notes in changelogs/{version}.md")
    return version, f"{mod_id}-{version}", notes


def release_files(directory, version, stem):
    files = [directory / name for name in (
        f"{stem}.jar", f"{stem}-sources.jar", f"Display-Music-{version}.zip"
    )]
    for file in files:
        if not file.is_file() or file.stat().st_size == 0:
            raise ValueError(f"Missing or empty release file: {file}")
    if set(directory.iterdir()) != set(files):
        raise ValueError("Release directory must contain exactly this version's deliverables")
    mod, _, bundle = files
    with ZipFile(bundle) as archive:
        for name in ("docs/README.md", "changelogs/README.md", f"changelogs/{version}.md"):
            if name not in archive.namelist():
                raise ValueError(f"Release ZIP is missing {name}")
        if archive.read(f"mods/{mod.name}") != mod.read_bytes():
            raise ValueError("Release ZIP must include the same mod JAR as the standalone file")
    return files


class GitHub:
    def __init__(self, token, api_url):
        self.token = token
        self.api_url = api_url.rstrip("/")

    def request(self, method, endpoint, data=None, *, missing_ok=False):
        url = endpoint if endpoint.startswith("https://") else self.api_url + endpoint
        binary = isinstance(data, bytes)
        body = data if binary else json.dumps(data).encode() if data is not None else None
        request = Request(url, data=body, method=method, headers={
            "Authorization": f"Bearer {self.token}",
            "Accept": "application/vnd.github+json",
            "Content-Type": "application/octet-stream" if binary else "application/json",
            "User-Agent": "Display-Music-release",
        })
        try:
            with urlopen(request, timeout=60) as response:
                content = response.read()
                return json.loads(content) if content else None
        except HTTPError as error:
            if missing_ok and error.code == 404:
                return None
            raise RuntimeError(f"GitHub {method} {endpoint}: HTTP {error.code}") from error


def releases(api, base):
    page = 1
    while True:
        batch = api.request("GET", f"{base}/releases?per_page=100&page={page}")
        yield from batch
        if len(batch) < 100:
            return
        page += 1


def ref_object(api, base, ref):
    response = api.request("GET", f"{base}/git/ref/{quote(ref.removeprefix('refs/'))}", missing_ok=True)
    return response["object"] if response else None


def commit_sha(api, base, target):
    while target and target["type"] == "tag":
        target = api.request("GET", f"{base}/git/tags/{target['sha']}")["object"]
    return target["sha"] if target and target["type"] == "commit" else None


def stable_version(tag):
    version = tag.removeprefix("v")
    if tag.startswith("v") and VERSION.fullmatch(version) and "-" not in version:
        return tuple(map(int, version.split(".")))
    return ()


def publish(api, repository, sha, ref, version, files, notes):
    tag = f"v{version}"
    tag_ref = f"refs/tags/{tag}"
    base = f"/repos/{repository}"
    default_branch = api.request("GET", base)["default_branch"]
    if ref not in (f"refs/heads/{default_branch}", tag_ref):
        raise ValueError("Only the default branch or the matching version tag can publish")
    if commit_sha(api, base, ref_object(api, base, ref)) != sha:
        print("Skipping an outdated build: the remote ref no longer points to this commit.")
        return None

    history = list(releases(api, base))
    existing = next((release for release in history if release["tag_name"] == tag), None)
    if existing and existing.get("immutable"):
        raise ValueError(f"Release {tag} is immutable; GitHub does not allow replacing it")
    stable_releases = (stable_version(release["tag_name"]) for release in history
                       if not release["draft"] and not release["prerelease"])
    prerelease = "-" in version
    make_latest = not prerelease and stable_version(tag) >= max(stable_releases, default=())

    # Keep the published release available until every replacement file has been uploaded.
    draft_tag = f"displaymusic-draft-{tag}"
    pending = next((release for release in history
                    if release["tag_name"] == draft_tag and release["draft"]), None)
    draft = {
        "tag_name": draft_tag,
        "target_commitish": sha,
        "name": f"Display Music {version}",
        "body": notes,
        "draft": True,
        "prerelease": prerelease,
    }
    if pending:
        release = api.request("PATCH", f"{base}/releases/{pending['id']}", draft)
        for asset in release["assets"]:
            api.request("DELETE", f"{base}/releases/assets/{asset['id']}")
    else:
        release = api.request("POST", f"{base}/releases", draft)

    upload_url = release["upload_url"].split("{", 1)[0]
    for file in files:
        api.request("POST", upload_url + "?" + urlencode({"name": file.name}), file.read_bytes())

    if commit_sha(api, base, ref_object(api, base, ref)) != sha:
        print("Leaving the release in draft: the remote ref moved during upload.")
        return None
    if ref != tag_ref:
        previous_tag = ref_object(api, base, tag_ref)
        if previous_tag is None:
            api.request("POST", f"{base}/git/refs", {"ref": tag_ref, "sha": sha})
        elif commit_sha(api, base, previous_tag) != sha:
            api.request("PATCH", f"{base}/git/refs/tags/{tag}", {"sha": sha, "force": True})

    if existing:
        api.request("DELETE", f"{base}/releases/{existing['id']}")
    published = api.request("PATCH", f"{base}/releases/{release['id']}", {
        "tag_name": tag, "draft": False, "make_latest": "true" if make_latest else "false",
    })
    return published["html_url"]


def main():
    if len(sys.argv) != 2 or sys.argv[1] not in ("check", "verify", "publish"):
        raise ValueError("Usage: release.py check|verify|publish")
    command = sys.argv[1]
    root = Path(__file__).resolve().parents[2]
    version, stem, notes = metadata(root)
    ref = os.environ.get("GITHUB_REF", "")
    if ref.startswith("refs/tags/") and ref != f"refs/tags/v{version}":
        raise ValueError("Tag must match mod_version in gradle.properties")
    if command == "check":
        if os.environ.get("GITHUB_OUTPUT"):
            with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
                output.write(f"version={version}\n")
        print(f"Validated release notes for v{version}")
        return

    files = release_files(root / "build" / "release", version, stem)
    if command == "verify":
        print(f"Validated {', '.join(file.name for file in files)}")
        return

    sha = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
    api = GitHub(os.environ["GH_TOKEN"], os.environ["GITHUB_API_URL"])
    url = publish(api, os.environ["GITHUB_REPOSITORY"], sha, ref, version, files,
                  notes.read_text(encoding="utf-8").strip())
    if url:
        print(f"Published Display Music {version}: {url}")
        if os.environ.get("GITHUB_STEP_SUMMARY"):
            with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
                summary.write(f"Published [Display Music {version}]({url}) from `{sha}`.\n")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, RuntimeError, BadZipFile, KeyError) as error:
        sys.exit(str(error))
