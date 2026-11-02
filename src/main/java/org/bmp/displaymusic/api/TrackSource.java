package org.bmp.displaymusic.api;

import net.minecraft.sounds.SoundSource;

import static java.util.Locale.ROOT;

/**
 * Откуда взят трек. Каждый источник можно включать и выключать отдельно в конфиге.
 */
public enum TrackSource {
    /** Фоновая музыка, выбранная менеджером музыки игры. */
    MUSIC,
    /** Пластинка, играющая в проигрывателе. */
    RECORD,
    /** Всё остальное: треки, добавленные через {@link DisplayMusicApi}, и звуки из других категорий. */
    CUSTOM;

    public String translationKey() {
        return "displaymusic.source." + name().toLowerCase(ROOT);
    }

    public static TrackSource fromCategory(SoundSource category) {
        return switch (category) {
            case MUSIC -> MUSIC;
            case RECORDS -> RECORD;
            default -> CUSTOM;
        };
    }
}
