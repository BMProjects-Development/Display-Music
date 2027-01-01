package org.bmp.displaymusic.client.render;

/** Время показа отсчитывается с первого полностью видимого кадра. */
final class PopupTimer {
    long shownAt;
    private long fullyVisibleAt = -1;
    double progress;
    boolean appearing;

    void restart(long now) {
        shownAt = now;
        fullyVisibleAt = -1;
    }

    boolean expired(long now, long duration) {
        return fullyVisibleAt >= 0 && now - fullyVisibleAt >= duration;
    }

    void update(long now, double delta, boolean visible, boolean always, long duration, int fadeIn, int fadeOut) {
        appearing = visible && (always || !expired(now, duration));
        if (appearing) {
            progress = Math.min(1, progress + delta / fadeIn);
            if (progress >= 1 && fullyVisibleAt < 0) {
                fullyVisibleAt = now;
            }
        } else {
            progress = Math.max(0, progress - delta / fadeOut);
        }
    }
}
