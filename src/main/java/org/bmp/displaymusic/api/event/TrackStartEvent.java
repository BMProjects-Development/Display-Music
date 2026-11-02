package org.bmp.displaymusic.api.event;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

import org.bmp.displaymusic.api.TrackInfo;

/**
 * Отправляется в {@code NeoForge.EVENT_BUS}, когда обнаружен новый трек, до того как его можно показать.
 * Отмените событие, чтобы проигнорировать трек, или замените информацию, чтобы переименовать его.
 */
public class TrackStartEvent extends Event implements ICancellableEvent {
    private TrackInfo info;

    public TrackStartEvent(TrackInfo info) {
        this.info = info;
    }

    public TrackInfo getInfo() {
        return info;
    }

    public void setInfo(TrackInfo info) {
        this.info = java.util.Objects.requireNonNull(info);
    }
}
