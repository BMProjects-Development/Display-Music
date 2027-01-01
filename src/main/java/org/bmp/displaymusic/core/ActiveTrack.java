package org.bmp.displaymusic.core;

import java.util.function.BooleanSupplier;

import javax.annotation.Nullable;

import net.minecraft.client.resources.sounds.SoundInstance;

import org.bmp.displaymusic.api.MusicProvider;
import org.bmp.displaymusic.api.TrackInfo;

/** Трек, который трекер сейчас считает играющим. */
public final class ActiveTrack {
    final Object key;
    TrackInfo info;
    private TrackInfo original;

    void refresh(TrackInfo incoming) {
        if (!original.equals(incoming)) {
            original = incoming;
            info = incoming;
        }
    }

    @Nullable
    final SoundInstance sound;
    /** Провайдер, который должен продолжать сообщать об этом треке {@code null} для треков на основе звука и для треков API. */
    @Nullable
    final MusicProvider owner;
    @Nullable
    BooleanSupplier playing;
    long durationMillis;

    boolean expired(long now) {
        return durationMillis > 0 && now - startedAt >= durationMillis;
    }

    final long startedAt;
    long lastSeenTick;
    /** True, как только опрос состояния увидел этот звук. */
    boolean polled;

    ActiveTrack(Object key, TrackInfo info, @Nullable SoundInstance sound, @Nullable MusicProvider owner, long startedAt) {
        this.key = key;
        this.info = info;
        this.original = info;
        this.sound = sound;
        this.owner = owner;
        this.startedAt = startedAt;
    }

    public TrackInfo info() {
        return info;
    }

    @Nullable
    public SoundInstance sound() {
        return sound;
    }
}
