package org.bmp.displaymusic.api;

import net.minecraft.client.resources.sounds.SoundInstance;

/**
 * Собственный обработчик музыки для модов, которые заменяют менеджер музыки или звуковой движок либо воспроизводят звук сами.
 * <p>
 * {@link #tick(TrackSink)} вызывается каждый клиентский тик в потоке рендеринга. Провайдер сообщает о каждом треке, который
 * играет прямо сейчас. Трек, о котором провайдер перестал сообщать, считается завершённым.
 */
@FunctionalInterface
public interface MusicProvider {
    void tick(TrackSink sink);

    interface TrackSink {
        /**
         * Сообщает о треке, которым провайдер полностью управляет. {@code key} определяет трек между тиками (подойдёт любой объект со стабильными
         * {@code equals}/{@code hashCode}). Отправка нового {@code info} с тем же ключом обновляет текст на месте.
         */
        void report(Object key, TrackInfo info);

        /**
         * Сообщает о ванильном экземпляре звука. Его название определяет цепочка резолверов, а трек заканчивается, когда менеджер звуков сообщит, что звук остановлен
         * (или, при {@code verifyWithSoundManager = false}, когда провайдер перестанет о нём сообщать).
         */
        void reportSound(SoundInstance sound);
    }
}
