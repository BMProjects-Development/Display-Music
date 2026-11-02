package org.bmp.displaymusic.api.event;

import javax.annotation.Nullable;

import net.neoforged.bus.api.Event;

import org.bmp.displaymusic.api.TrackInfo;

/**
 * Отправляется в {@code NeoForge.EVENT_BUS}, когда меняется трек, выбранный для отображения. Любая из сторон может быть {@code null}.
 */
public class TrackChangedEvent extends Event {
    @Nullable
    private final TrackInfo previous;
    @Nullable
    private final TrackInfo current;

    public TrackChangedEvent(@Nullable TrackInfo previous, @Nullable TrackInfo current) {
        this.previous = previous;
        this.current = current;
    }

    @Nullable
    public TrackInfo getPrevious() {
        return previous;
    }

    @Nullable
    public TrackInfo getCurrent() {
        return current;
    }
}
