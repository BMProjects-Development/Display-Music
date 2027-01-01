package org.bmp.displaymusic.config;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import org.bmp.displaymusic.DisplayMusic;
import org.bmp.displaymusic.core.MusicTracker;
import org.bmp.displaymusic.client.DisplayContext;
import org.bmp.displaymusic.config.ConfigEnums.Anchor;
import org.bmp.displaymusic.config.ConfigEnums.DisplayMode;
import org.bmp.displaymusic.config.ConfigEnums.Easing;
import org.bmp.displaymusic.config.ConfigEnums.Element;
import org.bmp.displaymusic.config.ConfigEnums.SlideDirection;
import org.bmp.displaymusic.config.ConfigEnums.TextAlign;

/**
 * Файл настроек клиента ({@code config/displaymusic-client.toml}). Изменения в файле или в меню настроек игры
 * вступают в силу без перезапуска.
 */
public final class DisplayMusicConfig {
    private static final Pattern ARGB = Pattern.compile("#?[0-9a-fA-F]{6}([0-9a-fA-F]{2})?");
    private static final Predicate<Object> IS_COLOR = o -> o instanceof String s && ARGB.matcher(s).matches();
    private static final Predicate<Object> IS_STRING = o -> o instanceof String;

    public record StyleValues(ModConfigSpec.ConfigValue<String> color, ModConfigSpec.ConfigValue<List<? extends String>> effects,
            ModConfigSpec.BooleanValue shadow, ModConfigSpec.BooleanValue bold, ModConfigSpec.BooleanValue italic,
            ModConfigSpec.BooleanValue underlined) {}

    public record ContextValues(ModConfigSpec.BooleanValue enabled, ModConfigSpec.EnumValue<DisplayMode> mode,
            ModConfigSpec.EnumValue<Anchor> anchor, ModConfigSpec.IntValue offsetX, ModConfigSpec.IntValue offsetY,
            ModConfigSpec.DoubleValue scale) {}

    // Общие настройки
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.DoubleValue POPUP_DURATION;
    public static final ModConfigSpec.BooleanValue REPLAY_ON_CONTEXT_CHANGE;
    public static final ModConfigSpec.BooleanValue HIDE_VANILLA_RECORD_MESSAGE;

    // Видимость
    public static final ModConfigSpec.BooleanValue HIDE_WHEN_HUD_HIDDEN;
    public static final ModConfigSpec.BooleanValue HIDE_WHEN_DEBUG_SCREEN;
    public static final ModConfigSpec.BooleanValue HIDE_WHEN_MUTED;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HIDDEN_SCREENS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SCREEN_CONTEXTS;

    // Источники
    public static final ModConfigSpec.BooleanValue SHOW_MUSIC;
    public static final ModConfigSpec.BooleanValue SHOW_RECORDS;
    public static final ModConfigSpec.BooleanValue SHOW_CUSTOM;
    public static final ModConfigSpec.BooleanValue SHOW_UNKNOWN_TRACKS;
    public static final ModConfigSpec.BooleanValue RECORDS_OVERRIDE_MUSIC;
    public static final ModConfigSpec.DoubleValue RECORD_MAX_DISTANCE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TRACKED_CATEGORIES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_SOUNDS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TRACK_NAMES;

    // Обнаружение музыки
    public static final ModConfigSpec.BooleanValue USE_SOUND_LISTENER;
    public static final ModConfigSpec.BooleanValue USE_ENGINE_EVENTS;
    public static final ModConfigSpec.BooleanValue USE_STATE_POLLING;
    public static final ModConfigSpec.BooleanValue USE_API_PROVIDERS;
    public static final ModConfigSpec.BooleanValue VERIFY_WITH_SOUND_MANAGER;
    public static final ModConfigSpec.IntValue UNVERIFIED_TIMEOUT;

    // Анимация
    public static final ModConfigSpec.BooleanValue ANIM_FADE;
    public static final ModConfigSpec.BooleanValue ANIM_SLIDE;
    public static final ModConfigSpec.BooleanValue ANIM_SCALE;
    public static final ModConfigSpec.IntValue FADE_IN_MS;
    public static final ModConfigSpec.IntValue FADE_OUT_MS;
    public static final ModConfigSpec.EnumValue<Easing> EASING_IN;
    public static final ModConfigSpec.EnumValue<Easing> EASING_OUT;
    public static final ModConfigSpec.EnumValue<SlideDirection> SLIDE_DIRECTION;
    public static final ModConfigSpec.IntValue SLIDE_DISTANCE;

    // Расположение элементов
    public static final ModConfigSpec.ConfigValue<List<? extends String>> LINES;
    public static final ModConfigSpec.EnumValue<TextAlign> TEXT_ALIGN;
    public static final ModConfigSpec.BooleanValue SHOW_ICON;
    public static final ModConfigSpec.ConfigValue<String> MUSIC_ICON;
    public static final ModConfigSpec.ConfigValue<String> RECORD_ICON;
    public static final ModConfigSpec.ConfigValue<String> CUSTOM_ICON;
    public static final ModConfigSpec.IntValue PADDING;
    public static final ModConfigSpec.IntValue LINE_SPACING;
    public static final ModConfigSpec.IntValue ICON_GAP;
    public static final ModConfigSpec.IntValue MIN_WIDTH;
    public static final ModConfigSpec.BooleanValue BACKGROUND;
    public static final ModConfigSpec.ConfigValue<String> BACKGROUND_COLOR;
    public static final ModConfigSpec.ConfigValue<String> BORDER_COLOR;

    public static final Map<Element, StyleValues> STYLES = new EnumMap<>(Element.class);
    public static final Map<DisplayContext, ContextValues> CONTEXTS = new EnumMap<>(DisplayContext.class);

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("General settings.").push("general");
        ENABLED = b.comment("Master switch for displaying track titles.")
                .define("enabled", true);
        POPUP_DURATION = b.comment("How long to show the title in POPUP contexts, in seconds, excluding animations.")
                .defineInRange("popupDurationSeconds", 6.0, 0.5, 600.0);
        REPLAY_ON_CONTEXT_CHANGE = b.comment(
                "If true, entering a POPUP context (for example, returning to the world from the pause menu)",
                "shows the title again for popupDurationSeconds, even if the track has already been playing.")
                .define("replayPopupOnContextChange", false);
        HIDE_VANILLA_RECORD_MESSAGE = b.comment(
                "Hide the vanilla \"Now playing: ...\" message above the hotbar when a music disc starts",
                "to avoid duplicating the overlay. Requires a selected record and a visible overlay in the current context.")
                .define("hideVanillaRecordMessage", true);
        b.pop();

        b.comment(
                "The title is shown only when ALL of these conditions are met:",
                "  1. general.enabled = true;",
                "  2. a track from an enabled source (see [sources]) is playing and its sound category is not muted;",
                "  3. the current context is not hidden by hiddenScreens or screenContexts;",
                "  4. enabled = true in the current context's section (see [contexts.*]);",
                "  5. in world contexts, the HUD is visible (hideWhenHudHidden) and the F3 debug screen is closed (hideWhenDebugScreen);",
                "  6. in POPUP mode, fewer than popupDurationSeconds have elapsed since the track appeared.",
                "Context resolution order: screenContexts -> hiddenScreens -> built-in rules",
                "(loading screen -> main menu -> settings -> out of world -> death -> pause -> chat -> inventory -> other).")
                .push("visibility");
        HIDE_WHEN_HUD_HIDDEN = b.comment("Hide the overlay in the world when the HUD is hidden with F1.")
                .define("hideWhenHudHidden", true);
        HIDE_WHEN_DEBUG_SCREEN = b.comment("Hide the overlay in the world when the F3 debug screen is open.")
                .define("hideWhenDebugScreen", true);
        HIDE_WHEN_MUTED = b.comment(
                "Hide the title when Master Volume or the track's sound category volume is 0",
                "(Music for background music, Jukebox/Note Blocks for music discs).",
                "Muted music has no title overlay.")
                .define("hideWhenSoundMuted", true);
        HIDDEN_SCREENS = b.comment(
                "Screens where the title is never shown. Use a fully qualified or simple class name.",
                "Use * as a wildcard. Example: [\"net.minecraft.client.gui.screens.inventory.BookViewScreen\", \"*JeiScreen\"]")
                .defineListAllowEmpty("hiddenScreens", List.of(), () -> "", IS_STRING);
        SCREEN_CONTEXTS = b.comment(
                "Map screens to contexts using \"<class or pattern>=<context>\".",
                "Contexts: " + contextList() + ", plus HIDDEN to hide the overlay.",
                "Use this to make a modded screen behave like another context, such as the pause menu.",
                "Example: [\"com.example.MyMenuScreen=PAUSE\", \"*QuestScreen=HIDDEN\"]")
                .defineListAllowEmpty("screenContexts", List.of(), () -> "", IS_STRING);
        b.pop();

        b.comment("Which sounds count as music.").push("sources");
        SHOW_MUSIC = b.comment("Show the game's background music (menus, the world, the Nether, the End, Creative mode, and so on).")
                .define("showMusic", true);
        SHOW_RECORDS = b.comment("Show music discs playing in jukeboxes. The title and artist come from the disc.")
                .define("showRecords", true);
        SHOW_CUSTOM = b.comment("Show tracks other mods add through the API and sounds from additional categories.")
                .define("showCustom", true);
        SHOW_UNKNOWN_TRACKS = b.comment(
                "Show tracks with unknown titles by deriving the title from the file name",
                "(music/game/sweden -> \"Sweden\"). If false, those tracks are ignored.")
                .define("showUnknownTracks", true);
        RECORDS_OVERRIDE_MUSIC = b.comment("Show the music disc when a disc and background music are playing at the same time.")
                .define("recordsOverrideMusic", true);
        RECORD_MAX_DISTANCE = b.comment(
                "Maximum distance from a jukebox in blocks. 0 uses the sound's audible range (64 blocks for music discs).")
                .defineInRange("recordMaxDistance", 0.0, 0.0, 1024.0);
        TRACKED_CATEGORIES = b.comment(
                "Sound categories to track: MASTER, MUSIC, RECORDS, WEATHER, BLOCKS, HOSTILE, NEUTRAL,",
                "PLAYERS, AMBIENT, VOICE. For example, add AMBIENT if a mod plays music in that category.")
                .defineListAllowEmpty("trackedCategories", List.of("MUSIC", "RECORDS"), () -> "MUSIC", IS_STRING);
        IGNORED_SOUNDS = b.comment(
                "Sounds whose titles should never be shown. Use a sound event or file ID. * is supported.",
                "Example: [\"minecraft:music.menu\", \"somemod:music/*\"]")
                .defineListAllowEmpty("ignoredSounds", List.of(), () -> "", IS_STRING);
        TRACK_NAMES = b.comment(
                "Custom track titles take precedence over other titles. Format: \"<id>=<Artist>|<Title>\" or \"<id>=<Title>\".",
                "The ID can be a sound file (minecraft:music/game/sweden) or a sound event (minecraft:music_disc.cat).",
                "Example: [\"minecraft:music/game/sweden=C418|Sweden (favorite)\"]",
                "Resource packs can also use displaymusic.track.<namespace>.<dot-separated path>.title and .author keys.")
                .defineListAllowEmpty("trackNames", List.of(), () -> "", IS_STRING);
        b.pop();

        b.comment(
                "How the mod detects music. Detection methods work together and duplicate reports are discarded.",
                "If another mod replaces the sound engine or music manager, disable any detection methods that stop working",
                "or use the API. The other mod can report tracks directly through DisplayMusicApi.")
                .push("detection");
        USE_SOUND_LISTENER = b.comment("Listen for sounds through SoundManager, as subtitles do. The listener fires whenever a sound starts.")
                .define("useSoundListener", true);
        USE_ENGINE_EVENTS = b.comment("Listen for the NeoForge sound engine events PlayStreamingSourceEvent and PlaySoundSourceEvent.")
                .define("useEngineEvents", true);
        USE_STATE_POLLING = b.comment(
                "Poll MusicManager for the current track and LevelRenderer for active jukeboxes every tick.",
                "This works even when another mod starts music without firing events.")
                .define("useStatePolling", true);
        USE_API_PROVIDERS = b.comment("Poll music providers registered by other mods through the API.")
                .define("useApiProviders", true);
        VERIFY_WITH_SOUND_MANAGER = b.comment(
                "Use SoundManager.isActive to verify that a sound is still playing. Disable this if another mod replaces the sound engine",
                "and isActive always returns false. A track then counts as playing while it is detected by polling",
                "(useStatePolling) or until unverifiedTrackTimeoutSeconds elapses.")
                .define("verifyWithSoundManager", true);
        UNVERIFIED_TIMEOUT = b.comment(
                "Applies only when verifyWithSoundManager = false. How many seconds to keep a track detected only through events",
                "(without polling). 0 keeps it until another track appears.")
                .defineInRange("unverifiedTrackTimeoutSeconds", 240, 0, 3600);
        b.pop();

        b.comment("Entrance and exit animations. Effects can be combined.").push("animation");
        ANIM_FADE = b.comment("Smoothly change opacity.").define("fade", true);
        ANIM_SLIDE = b.comment("Slide in from an edge (see slideDirection).").define("slide", true);
        ANIM_SCALE = b.comment("Scale up from the center. Pairs well with easingIn = BACK or ELASTIC.").define("scale", false);
        FADE_IN_MS = b.comment("Entrance duration in milliseconds.").defineInRange("fadeInMs", 450, 1, 10000);
        FADE_OUT_MS = b.comment("Exit duration in milliseconds. Also used when the track changes.")
                .defineInRange("fadeOutMs", 500, 1, 10000);
        EASING_IN = b.comment("Entrance easing: LINEAR, SINE, QUAD, CUBIC, QUART, EXPO, BACK, ELASTIC, BOUNCE.")
                .defineEnum("easingIn", Easing.CUBIC);
        EASING_OUT = b.comment("Exit easing.").defineEnum("easingOut", Easing.CUBIC);
        SLIDE_DIRECTION = b.comment("Slide-in direction: AUTO (from the nearest edge based on anchor), LEFT, RIGHT, UP, DOWN.")
                .defineEnum("slideDirection", SlideDirection.AUTO);
        SLIDE_DISTANCE = b.comment("Slide distance in GUI pixels.").defineInRange("slideDistance", 24, 0, 500);
        b.pop();

        b.comment("Overlay layout.").push("layout");
        LINES = b.comment(
                "Text lines. Placeholders: {title} (track title), {author} (artist), {source} (source: Music/Music Disc).",
                "Other text uses [style.plainText]. A group in [square brackets] is shown",
                "only when all its placeholders are non-empty. A line with all placeholders empty is skipped.",
                "Use a backslash to escape literal braces and brackets: \\{ \\[ \\].",
                "Examples: [\"{title}\", \"{author}\"] or [\"{title}[ - {author}]\"]")
                .defineList("lines", List.of("{title}", "[{author}]"), () -> "{title}", IS_STRING);
        TEXT_ALIGN = b.comment("Line alignment: AUTO (based on anchor), LEFT, CENTER, RIGHT.")
                .defineEnum("textAlign", TextAlign.AUTO);
        SHOW_ICON = b.comment("Show an item icon to the left of the text. Music discs use the disc item itself.")
                .define("showIcon", true);
        MUSIC_ICON = b.comment("Background music icon (item ID).").define("musicIcon", "minecraft:note_block", IS_STRING);
        RECORD_ICON = b.comment("Fallback icon when the music disc item cannot be found.")
                .define("recordIcon", "minecraft:jukebox", IS_STRING);
        CUSTOM_ICON = b.comment("Icon for other tracks when the mod does not supply one.").define("customIcon", "minecraft:note_block", IS_STRING);
        PADDING = b.comment("Inner padding in pixels.").defineInRange("padding", 4, 0, 50);
        LINE_SPACING = b.comment("Space between lines in pixels.").defineInRange("lineSpacing", 2, 0, 50);
        ICON_GAP = b.comment("Space between the icon and the text in pixels.").defineInRange("iconGap", 5, 0, 50);
        MIN_WIDTH = b.comment("Minimum overlay width in pixels (0 sizes it to the text).").defineInRange("minWidth", 0, 0, 1000);
        BACKGROUND = b.comment("Draw a background.").define("background", true);
        BACKGROUND_COLOR = b.comment("Background color in #AARRGGBB or #RRGGBB format.").define("backgroundColor", "#A0101018", IS_COLOR);
        BORDER_COLOR = b.comment("Border color in #AARRGGBB format. A fully transparent color hides the border.").define("borderColor", "#60FFFFFF", IS_COLOR);
        b.pop();

        b.comment(
                "Styles for each part of the text. Effects run in list order. Use \"id\" or \"id:parameter=value,...\".",
                "Built-in effects:",
                "  rainbow:speed=0.5,spread=0.06,saturation=0.75,brightness=1 - animated rainbow",
                "  gradient:from=#FF5F6D,to=#FFC371,speed=0 - gradient (moves when speed > 0)",
                "  shake:intensity=1,speed=20 - shake",
                "  wave:amplitude=1.5,speed=1,spread=0.5 - wave",
                "  bounce:amplitude=2,speed=1.5,spread=0.4 - bounce",
                "  pulse:speed=1,min=0.4 - pulsing opacity",
                "  blink:speed=2,min=0 - blinking",
                "  glitch:chance=0.04,intensity=2,speed=12 - glitch",
                "  typewriter:speed=25,delay=0 - typewriter entrance",
                "  cascade:delay=0.03,duration=0.3,offset=4 - staggered character entrance",
                "  color:value=#FFFFFF - set the text color",
                "Other mods can add effects through the API.")
                .push("style");
        defineStyle(b, Element.TITLE, "Track title.", "#FFFFFF", List.of("rainbow"), true, false);
        defineStyle(b, Element.AUTHOR, "Artist.", "#C8C8D2", List.of("shake:intensity=0.6"), false, false);
        defineStyle(b, Element.SOURCE, "The {source} placeholder.", "#9A9AA8", List.of(), false, true);
        defineStyle(b, Element.TEXT, "Plain text in layout lines.", "#FFD86B", List.of("pulse:speed=0.8,min=0.6"), false, false);
        b.pop();

        b.comment(
                "Settings for each player context:",
                "  enabled - whether to show the title in this context;",
                "  mode - POPUP (for popupDurationSeconds after the track starts) or ALWAYS (while it plays);",
                "  anchor - screen corner or edge: TOP_LEFT, TOP_CENTER, TOP_RIGHT, CENTER_LEFT, CENTER, CENTER_RIGHT,",
                "             BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT;",
                "  offsetX/offsetY - inward offset from the screen edge (for CENTER, moves right and down);",
                "  scale - overlay scale.")
                .push("contexts");
        for (DisplayContext context : DisplayContext.values()) {
            b.comment(context.description).push(context.key());
            CONTEXTS.put(context, new ContextValues(
                    b.define("enabled", context.enabledByDefault),
                    b.defineEnum("mode", context.defaultMode),
                    b.defineEnum("anchor", context.defaultAnchor),
                    b.defineInRange("offsetX", 6, -10000, 10000),
                    b.defineInRange("offsetY", 6, -10000, 10000),
                    b.defineInRange("scale", 1.0, 0.25, 5.0)));
            b.pop();
        }
        b.pop();

        SPEC = b.build();
    }

    private DisplayMusicConfig() {}

    private static void defineStyle(ModConfigSpec.Builder b, Element element, String comment, String color, List<String> effects,
            boolean shadowBold, boolean italic) {
        b.comment(comment).push(element.configKey);
        STYLES.put(element, new StyleValues(
                b.comment("Text color in #RRGGBB format. Color effects override it.").define("color", color, IS_COLOR),
                b.comment("Text effects.").defineListAllowEmpty("effects", effects, () -> "rainbow", IS_STRING),
                b.define("shadow", true),
                b.define("bold", shadowBold),
                b.define("italic", italic),
                b.define("underlined", false)));
        b.pop();
    }

    private static String contextList() {
        StringBuilder sb = new StringBuilder();
        for (DisplayContext context : DisplayContext.values()) {
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(context.name());
        }
        return sb.toString();
    }

    public static boolean isLoaded() {
        return SPEC.isLoaded();
    }

    public static void onConfigEvent(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC && !(event instanceof ModConfigEvent.Unloading)) {
            ConfigCache.invalidate();
            MusicTracker.INSTANCE.enqueue(MusicTracker.INSTANCE::reloadSounds);
            DisplayMusic.LOGGER.debug("Display Music config reloaded");
        }
    }
}
