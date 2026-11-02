package org.bmp.displaymusic.api;

import javax.annotation.Nullable;

/**
 * Превращает играющий звук в название трека и автора.
 * <p>
 * Резолверы опрашиваются в порядке приоритета (сначала самый высокий), и побеждает первый непустой ответ.
 * Встроенные приоритеты: переопределения из конфига {@code 1000}, ключи языка {@code 500}, песни проигрывателя {@code -100}, запасной вариант по имени файла {@code -1000}.
 */
@FunctionalInterface
public interface TrackResolver {
    /**
     * @return информация о треке или {@code null}, чтобы попробовал следующий резолвер
     */
    @Nullable
    TrackInfo resolve(SoundContext context);
}
