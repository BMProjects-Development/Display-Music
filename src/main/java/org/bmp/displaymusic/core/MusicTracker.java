package org.bmp.displaymusic.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;

import javax.annotation.Nullable;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.sound.SoundEvent;
import net.neoforged.neoforge.common.NeoForge;

import org.bmp.displaymusic.DisplayMusic;
import org.bmp.displaymusic.api.MusicProvider;
import org.bmp.displaymusic.api.SoundContext;
import org.bmp.displaymusic.api.TrackInfo;
import org.bmp.displaymusic.api.TrackSource;
import org.bmp.displaymusic.api.event.TrackChangedEvent;
import org.bmp.displaymusic.api.event.TrackStartEvent;
import org.bmp.displaymusic.client.render.NowPlayingOverlay;
import org.bmp.displaymusic.config.ConfigCache;
import org.bmp.displaymusic.config.DisplayMusicConfig;
import org.jetbrains.annotations.NotNull;

import static java.util.Objects.requireNonNull;

/**
 * Собирает играющие треки из всех источников обнаружения и выбирает тот, который нужно показать.
 * <p>
 * Источники: хук {@link SoundEventListener} менеджера звуков, события источников звука NeoForge, опрос ванильного
 * состояния музыки ({@link VanillaStateProvider}) и провайдеры API. Один и тот же звук, о котором сообщили несколько источников, учитывается один раз.
 */
public final class MusicTracker implements SoundEventListener {
    public static final MusicTracker INSTANCE = new MusicTracker();
    private static final int POLL_GRACE_TICKS = 20;

    private final Map<Object, ActiveTrack> tracks = new LinkedHashMap<>();
    private final Set<SoundInstance> rejected = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<SoundInstance, Boolean> filtered = new WeakHashMap<>();
    private final Map<ProviderKey, Long> canceledReports = new LinkedHashMap<>();
    private final Set<ResourceLocation> failedProviders = new HashSet<>();
    private final Queue<Runnable> pending = new ConcurrentLinkedQueue<>();
    private long tickCount;
    @Nullable
    private ActiveTrack current;
    @Nullable
    private volatile TrackInfo currentInfo;
    private volatile List<TrackInfo> activeInfos = List.of();

    private MusicTracker() {}

    public void enqueue(Runnable task) {
        pending.add(task);
    }

    @Override
    public void onPlaySound(@NotNull SoundInstance sound, @NotNull WeighedSoundEvents accessor, float range) {
        if (DisplayMusicConfig.isLoaded() && DisplayMusicConfig.USE_SOUND_LISTENER.get()) {
            enqueue(() -> offerSound(sound, false));
        }
    }

    /** NeoForge отправляет их из потока звука, поэтому работа ставится в очередь. */
    public void onEngineEvent(SoundEvent.SoundSourceEvent event) {
        if (DisplayMusicConfig.isLoaded() && DisplayMusicConfig.USE_ENGINE_EVENTS.get()) {
            SoundInstance sound = event.getSound();
            enqueue(() -> offerSound(sound, false));
        }
    }

    public void offerSound(SoundInstance sound, boolean polled) {
        if (filtered.containsKey(sound)) {
            return;
        }
        if (!ConfigCache.get().categories.contains(sound.getSource())) {
            filtered.put(sound, polled);
            return;
        }
        ActiveTrack existing = tracks.get(sound);
        if (existing != null) {
            if (polled) {
                existing.polled = true;
                existing.lastSeenTick = tickCount;
            }
            return;
        }
        if (rejected.contains(sound)) {
            return;
        }
        if (isStoppedByMutedCategory(sound)) {
            rejected.add(sound);
            return;
        }
        SoundManager soundManager = Minecraft.getInstance().getSoundManager();
        if (DisplayMusicConfig.VERIFY_WITH_SOUND_MANAGER.get() && !soundManager.isActive(sound)) {
            return;
        }
        TrackInfo info = resolve(sound);
        if (info == null) {
            filtered.put(sound, polled);
            return;
        }
        ActiveTrack track = new ActiveTrack(sound, info, sound, null, Util.getMillis());
        track.polled = polled;
        track.lastSeenTick = tickCount;
        if (!add(track)) {
            rejected.add(sound);
        }
    }

    public void reloadSounds() {
        if (tracks.isEmpty() && filtered.isEmpty()) {
            return;
        }
        Map<SoundInstance, Boolean> retry = new LinkedHashMap<>(filtered);
        filtered.clear();
        ConfigCache cache = ConfigCache.get();
        tracks.values().removeIf(track -> {
            SoundInstance sound = track.sound;
            if (sound == null) {
                return false;
            }
            TrackInfo info = cache.categories.contains(sound.getSource()) ? resolve(sound) : null;
            if (info == null) {
                filtered.put(sound, track.polled);
                return true;
            }
            track.refresh(info);
            return false;
        });
        // Опрос сам повторно сообщит об играющих звуках.
        SoundManager manager = Minecraft.getInstance().getSoundManager();
        retry.forEach((sound, polled) -> {
            if (!polled && manager.isActive(sound)) {
                offerSound(sound, false);
            }
        });
    }

    public void startCustom(Object key, TrackInfo info, @Nullable BooleanSupplier playing, long durationMillis) {
        requireNonNull(info, "info");
        ActiveTrack existing = tracks.get(key);
        if (existing != null) {
            existing.info = info;
            existing.playing = playing;
            return;
        }
        ActiveTrack track = new ActiveTrack(key, info, null, null, Util.getMillis());
        track.playing = playing;
        track.durationMillis = durationMillis;
        add(track);
    }

    public void stopCustom(Object key) {
        tracks.remove(key);
    }

    @Nullable
    public ActiveTrack current() {
        return current;
    }

    @Nullable
    public TrackInfo currentInfo() {
        return currentInfo;
    }

    public List<TrackInfo> activeInfos() {
        return activeInfos;
    }

    private boolean add(ActiveTrack track) {
        TrackStartEvent event = NeoForge.EVENT_BUS.post(new TrackStartEvent(track.info));
        if (event.isCanceled()) {
            return false;
        }
        track.info = event.getInfo();
        tracks.put(track.key, track);
        DisplayMusic.LOGGER.debug("Track started: {} - {} ({})", track.info.author().getString(), track.info.title().getString(),
                track.info.id());
        return true;
    }

    @Nullable
    private static TrackInfo resolve(SoundInstance sound) {
        ConfigCache cache = ConfigCache.get();
        SoundSource category = sound.getSource();
        ResourceLocation eventId = sound.getLocation();
        Sound resolved = sound.getSound();
        ResourceLocation soundId = resolved == SoundManager.EMPTY_SOUND || resolved == SoundManager.INTENTIONALLY_EMPTY_SOUND ? null : resolved.getLocation();
        if (cache.isIgnored(eventId, soundId)) {
            return null;
        }
        return TrackResolvers.resolve(new SoundContext(sound, eventId, soundId, category));
    }

    public void tick() {
        if (!DisplayMusicConfig.isLoaded()) {
            return;
        }
        tickCount++;
        Runnable task;
        while ((task = pending.poll()) != null) {
            try {
                task.run();
            } catch (RuntimeException e) {
                DisplayMusic.LOGGER.error("Display Music task failed", e);
            }
        }
        tickProviders();
        canceledReports.values().removeIf(lastSeen -> lastSeen < tickCount);
        removeFinished();
        select();
        suppressVanillaRecordMessage();
    }

    private void tickProviders() {
        boolean polling = DisplayMusicConfig.USE_STATE_POLLING.get();
        boolean api = DisplayMusicConfig.USE_API_PROVIDERS.get();
        for (ApiRegistry.RegisteredProvider registered : ApiRegistry.providers()) {
            if (registered.builtin() ? !polling : !api) {
                continue;
            }
            MusicProvider provider = registered.provider();
            try {
                provider.tick(new MusicProvider.TrackSink() {
                    @Override
                    public void report(Object key, TrackInfo info) {
                        requireNonNull(info, "info");
                        ProviderKey providerKey = new ProviderKey(provider, key);
                        if (canceledReports.replace(providerKey, tickCount) != null) {
                            return;
                        }
                        ActiveTrack existing = tracks.get(providerKey);
                        if (existing != null) {
                            existing.refresh(info);
                            existing.lastSeenTick = tickCount;
                            return;
                        }
                        ActiveTrack track = new ActiveTrack(providerKey, info, null, provider, Util.getMillis());
                        track.lastSeenTick = tickCount;
                        if (!add(track)) {
                            canceledReports.put(providerKey, tickCount);
                        }
                    }

                    @Override
                    public void reportSound(SoundInstance sound) {
                        offerSound(sound, true);
                    }
                });
            } catch (RuntimeException e) {
                if (failedProviders.add(registered.id())) {
                    DisplayMusic.LOGGER.error("Music provider {} failed, further errors are not logged", registered.id(), e);
                }
            }
        }
    }

    private void removeFinished() {
        long now = Util.getMillis();
        boolean verify = DisplayMusicConfig.VERIFY_WITH_SOUND_MANAGER.get();
        long timeout = DisplayMusicConfig.UNVERIFIED_TIMEOUT.get() * 1000L;
        Iterator<ActiveTrack> iterator = tracks.values().iterator();
        while (iterator.hasNext()) {
            ActiveTrack track = iterator.next();
            boolean finished;
            if (track.sound != null && isStoppedByMutedCategory(track.sound)) {
                rejected.add(track.sound);
                finished = true;
            } else if (track.expired(now)) {
                finished = true;
            } else if (track.owner != null) {
                finished = track.lastSeenTick < tickCount;
            } else if (track.playing != null) {
                try {
                    finished = !track.playing.getAsBoolean();
                } catch (RuntimeException e) {
                    DisplayMusic.LOGGER.warn("Stopping track after isPlaying failed", e);
                    finished = true;
                }
            } else if (track.sound != null) {
                if (verify) {
                    finished = !Minecraft.getInstance().getSoundManager().isActive(track.sound);
                } else if (track.polled) {
                    finished = tickCount - track.lastSeenTick > POLL_GRACE_TICKS;
                } else {
                    finished = timeout > 0 && now - track.startedAt > timeout;
                }
            } else {
                finished = false;
            }
            if (finished) {
                iterator.remove();
            }
        }
        if (!verify && timeout == 0) {
            ActiveTrack newest = null;
            for (ActiveTrack track : tracks.values()) {
                if (track.sound != null && !track.polled && (newest == null || track.startedAt >= newest.startedAt)) {
                    newest = track;
                }
            }
            ActiveTrack keep = newest;
            tracks.values().removeIf(track -> track.sound != null && !track.polled && track != keep);
        }
    }

    /**
     * Ванильный движок останавливает все звуки категории с нулевой громкостью и убирает их из {@code instanceToChannel},
     * но забывает убрать из {@code soundDeleteTime}, поэтому {@link SoundManager#isActive} для них навсегда возвращает true.
     * Громкость «Общая» звуки не останавливает, она только меняет громкость слушателя.
     */
    private static boolean isStoppedByMutedCategory(SoundInstance sound) {
        SoundSource category = sound.getSource();
        return category != SoundSource.MASTER && Minecraft.getInstance().options.getSoundSourceVolume(category) <= 0;
    }

    private void select() {
        boolean recordsFirst = DisplayMusicConfig.RECORDS_OVERRIDE_MUSIC.get();
        ActiveTrack best = null;
        List<TrackInfo> infos = new ArrayList<>(tracks.size());
        for (ActiveTrack track : tracks.values()) {
            infos.add(track.info);
            if (!isDisplayable(track)) {
                continue;
            }
            if (best == null) {
                best = track;
                continue;
            }
            boolean trackRecord = track.info.source() == TrackSource.RECORD;
            boolean bestRecord = best.info.source() == TrackSource.RECORD;
            if (recordsFirst && trackRecord != bestRecord) {
                if (trackRecord) {
                    best = track;
                }
            } else if (track.startedAt >= best.startedAt) {
                best = track;
            }
        }
        activeInfos = List.copyOf(infos);
        if (best != current) {
            TrackInfo previous = current != null ? current.info : null;
            current = best;
            currentInfo = best != null ? best.info : null;
            NeoForge.EVENT_BUS.post(new TrackChangedEvent(previous, currentInfo));
        } else if (best != null) {
            currentInfo = best.info;
        }
    }

    private static boolean isDisplayable(ActiveTrack track) {
        TrackInfo info = track.info;
        boolean sourceEnabled = switch (info.source()) {
            case MUSIC -> DisplayMusicConfig.SHOW_MUSIC.get();
            case RECORD -> DisplayMusicConfig.SHOW_RECORDS.get();
            case CUSTOM -> DisplayMusicConfig.SHOW_CUSTOM.get();
        };
        if (!sourceEnabled) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (DisplayMusicConfig.HIDE_WHEN_MUTED.get()) {
            if (mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0) {
                return false;
            }
            SoundSource category = info.category() != null ? info.category() : track.sound != null ? track.sound.getSource() : null;
            if (category != null && category != SoundSource.MASTER && mc.options.getSoundSourceVolume(category) <= 0) {
                return false;
            }
        }
        SoundInstance sound = track.sound;
        Player player = sound == null ? null : mc.player;
        if (sound != null && player != null && !sound.isRelative() && sound.getAttenuation() == SoundInstance.Attenuation.LINEAR) {
            double range = DisplayMusicConfig.RECORD_MAX_DISTANCE.get();
            if (range <= 0) {
                Sound resolved = sound.getSound();
                range = Math.max(sound.getVolume(), 1) * (resolved != null ? resolved.getAttenuationDistance() : 16);
            }
            if (player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) > range * range) {
                return false;
            }
        }
        return true;
    }

    private void suppressVanillaRecordMessage() {
        if (current == null || current.info.source() != TrackSource.RECORD
                || !DisplayMusicConfig.HIDE_VANILLA_RECORD_MESSAGE.get() || !NowPlayingOverlay.INSTANCE.canShow(current)) {
            return;
        }
        var gui = Minecraft.getInstance().gui;
        if (gui.overlayMessageTime > 0 && gui.overlayMessageString != null
                && gui.overlayMessageString.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("record.nowPlaying")) {
            gui.overlayMessageTime = 0;
        }
    }

    private record ProviderKey(MusicProvider provider, Object key) {}
}
