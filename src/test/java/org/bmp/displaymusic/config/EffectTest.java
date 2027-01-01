package org.bmp.displaymusic.config;

import java.util.concurrent.atomic.AtomicInteger;
import org.bmp.displaymusic.api.effect.GlyphContext;
import org.bmp.displaymusic.api.effect.TextEffect;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EffectTest {
    @Test
    void disablesOnlyFailedInstanceUntilReload() {
        AtomicInteger calls = new AtomicInteger();
        TextEffect broken = glyph -> {
            calls.incrementAndGet();
            glyph.visible = false;
            throw new IllegalStateException();
        };
        GlyphContext glyph = new GlyphContext();
        glyph.reset(42);
        TextEffect guarded = ConfigCache.guard("broken", broken);
        guarded.apply(glyph);
        guarded.apply(glyph);
        assertTrue(glyph.visible);
        assertEquals(1, calls.get());
        ConfigCache.guard("broken", broken).apply(glyph);
        assertEquals(2, calls.get());
    }
}
