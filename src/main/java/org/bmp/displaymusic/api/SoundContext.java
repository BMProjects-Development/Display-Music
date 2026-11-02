package org.bmp.displaymusic.api;

import javax.annotation.Nullable;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/**
 * Звук, который начал играть и которому нужно имя.
 *
 * @param instance играющий звук, {@code null}, если пользовательский движок знает только id
 * @param eventId id звукового события, например {@code minecraft:music.game} или {@code minecraft:music_disc.cat}
 * @param soundId конкретный звук, выбранный из события, например {@code minecraft:music/game/sweden} или {@code null}, если неизвестен
 * @param category категория звука, в которой он играет
 */
public record SoundContext(@Nullable SoundInstance instance, ResourceLocation eventId, @Nullable ResourceLocation soundId,
        SoundSource category) {

    /** Самый конкретный доступный id: звуковой файл, если он известен, иначе событие. */
    public ResourceLocation mostSpecificId() {
        return soundId != null ? soundId : eventId;
    }

    public TrackSource defaultSource() {
        return TrackSource.fromCategory(category);
    }
}
