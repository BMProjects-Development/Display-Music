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
    @Nullable
    final SoundInstance sound;
    /** Провайдер, который должен продолжать сообщать об этом треке {@code null} для треков на основе звука и для треков API. */
    @Nullable
    final MusicProvider owner;
    @Nullable
    BooleanSupplier playing;
    /** Абсолютное время {@code Util.getMillis()}, когда трек заканчивается {@code 0} = без ограничения. */
    long expiresAt;
    final long startedAt;
    long lastSeenTick;
    /** True, как только опрос состояния увидел этот звук. */
    boolean polled;

    ActiveTrack(Object key, TrackInfo info, @Nullable SoundInstance sound, @Nullable MusicProvider owner, long startedAt) {
        this.key = key;
        this.info = info;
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
