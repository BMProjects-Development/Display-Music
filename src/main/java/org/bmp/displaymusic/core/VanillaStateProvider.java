package org.bmp.displaymusic.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;

import org.bmp.displaymusic.api.MusicProvider;

/**
 * Опрашивает то, что ванилла считает играющим: текущий трек менеджера музыки и проигрыватели, известные рендереру уровня.
 * Ловит музыку, запущенную в обход звуковых событий, например модами, которые заменяют звуковой движок.
 */
public final class VanillaStateProvider implements MusicProvider {
    @Override
    public void tick(TrackSink sink) {
        Minecraft mc = Minecraft.getInstance();
        SoundInstance music = mc.getMusicManager().currentMusic;
        if (music != null) {
            sink.reportSound(music);
        }
        if (mc.level != null) {
            for (SoundInstance record : mc.levelRenderer.playingJukeboxSongs.values()) {
                sink.reportSound(record);
            }
        }
    }
}
