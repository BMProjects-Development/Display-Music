package org.bmp.displaymusic.client.render;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PopupTimerTest {
    @Test
    void longEntranceDoesNotConsumePopup() {
        PopupTimer timer = new PopupTimer();
        timer.restart(0);
        for (int now = 10; now <= 10000; now += 10) {
            timer.update(now, 10, true, false, 500, 10000, 200);
        }
        assertEquals(1f, timer.progress);
        assertFalse(timer.expired(10499, 500));
        assertTrue(timer.expired(10500, 500));
    }

    @Test
    void replayBeforeExpiryGivesFullDuration() {
        PopupTimer timer = new PopupTimer();
        timer.restart(0);
        timer.update(10, 10, true, false, 500, 10, 10);
        timer.restart(410);
        timer.update(410, 10, true, false, 500, 10, 10);
        assertFalse(timer.expired(909, 500));
        assertTrue(timer.expired(910, 500));
    }
}
