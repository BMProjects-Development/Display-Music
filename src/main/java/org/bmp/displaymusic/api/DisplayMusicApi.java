package org.bmp.displaymusic.api;

import java.util.List;
import java.util.function.BooleanSupplier;

import javax.annotation.Nullable;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;

import org.bmp.displaymusic.api.effect.TextEffectFactory;
import org.bmp.displaymusic.core.ApiRegistry;
import org.bmp.displaymusic.core.MusicTracker;

/**
 * Публичная точка входа Display Music. Только для клиента.
 * <p>
 * Методы регистрации можно вызывать в любое время, в том числе из конструкторов модов. Методы для треков можно вызывать из любого
 * потока: они ставятся в очередь и применяются на следующем клиентском тике.
 *
 * <pre>{@code
 * // Назвать музыку своего мода
 * DisplayMusicApi.registerResolver(ResourceLocation.fromNamespaceAndPath("mymod", "names"), 0, ctx ->
 *         ctx.eventId().getNamespace().equals("mymod") ? TrackInfo.of("Me", "Boss Theme", TrackSource.CUSTOM) : null);
 *
 * // Показать музыку, которую воспроизводит ваш собственный аудиодвижок
 * DisplayMusicApi.startTrack(myStream, TrackInfo.of("Artist", "Song", TrackSource.CUSTOM), myStream::isPlaying);
 *
 * // Новый текстовый эффект, который можно использовать в конфиге как "blink:speed=4"
 * DisplayMusicApi.registerEffect("blink", params -> {
 *     float speed = params.getFloat("speed", 2);
 *     return glyph -> glyph.visible = (glyph.time * speed) % 1 < 0.5f;
 * });
 * }</pre>
 */
public final class DisplayMusicApi {
    private DisplayMusicApi() {}

    /** Добавляет резолвер, который называет звуки. Резолвер с тем же id заменяет старый. */
    public static void registerResolver(ResourceLocation id, int priority, TrackResolver resolver) {
        ApiRegistry.registerResolver(id, priority, resolver);
    }

    /** Добавляет собственный обработчик музыки, опрашиваемый каждый тик. Провайдер с тем же id заменяет старый. */
    public static void registerProvider(ResourceLocation id, MusicProvider provider) {
        ApiRegistry.registerProvider(id, provider, false);
    }

    /** Добавляет текстовый эффект, который можно использовать в списках {@code effects} конфига. */
    public static void registerEffect(String id, TextEffectFactory factory) {
        ApiRegistry.registerEffect(id, factory);
    }

    /**
     * Показывает трек, пока {@code isPlaying} возвращает true.
     *
     * @param key любой объект, идентифицирующий трек; повторный запуск с равным ключом заменяет информацию
     */
    public static void startTrack(Object key, TrackInfo info, BooleanSupplier isPlaying) {
        MusicTracker.INSTANCE.enqueue(() -> MusicTracker.INSTANCE.startCustom(key, info, isPlaying, 0));
    }

    /** Показывает трек в течение фиксированного времени, например для разового джингла. */
    public static void showTrack(TrackInfo info, long durationMillis) {
        if (durationMillis <= 0) {
            throw new IllegalArgumentException("durationMillis must be positive");
        }
        Object key = new Object();
        MusicTracker.INSTANCE.enqueue(() -> MusicTracker.INSTANCE.startCustom(key, info, null, durationMillis));
    }

    public static void stopTrack(Object key) {
        MusicTracker.INSTANCE.enqueue(() -> MusicTracker.INSTANCE.stopCustom(key));
    }

    /**
     * Передаёт экземпляр звука трекеру. Полезно для модов, чей звуковой движок не проходит через ванильный
     * {@code SoundEngine#play}: звук получает название от цепочки резолверов так же, как любой ванильный звук.
     */
    public static void offerSound(SoundInstance sound) {
        MusicTracker.INSTANCE.enqueue(() -> MusicTracker.INSTANCE.offerSound(sound, false));
    }

    /** Трек, выбранный сейчас для отображения, или {@code null}. */
    @Nullable
    public static TrackInfo getCurrentTrack() {
        return MusicTracker.INSTANCE.currentInfo();
    }

    /** Все треки, которые играют прямо сейчас, включая отфильтрованные из отображения. */
    public static List<TrackInfo> getActiveTracks() {
        return MusicTracker.INSTANCE.activeInfos();
    }
}
