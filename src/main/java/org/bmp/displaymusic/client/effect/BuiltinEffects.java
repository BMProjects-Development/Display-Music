package org.bmp.displaymusic.client.effect;

import net.minecraft.util.Mth;

import org.bmp.displaymusic.core.ApiRegistry;

/** Эффекты, доступные из коробки. Параметры и значения по умолчанию перечислены в комментарии конфига к {@code [style]}. */
public final class BuiltinEffects {
    private BuiltinEffects() {}

    public static void register() {
        ApiRegistry.registerEffect("color", params -> {
            int rgb = params.getColor("value", 0xFFFFFF);
            return glyph -> glyph.rgb = rgb;
        });

        ApiRegistry.registerEffect("rainbow", params -> {
            float speed = params.getFloat("speed", 0.5f);
            float spread = params.getFloat("spread", 0.06f);
            float saturation = params.getFloat("saturation", 0.75f);
            float brightness = params.getFloat("brightness", 1f);
            return glyph -> {
                float hue = glyph.time * speed - glyph.index * spread;
                glyph.rgb = Mth.hsvToRgb(hue - Mth.floor(hue), saturation, brightness);
            };
        });

        ApiRegistry.registerEffect("gradient", params -> {
            int from = params.getColor("from", 0xFF5F6D);
            int to = params.getColor("to", 0xFFC371);
            float speed = params.getFloat("speed", 0);
            return glyph -> {
                float t = glyph.count <= 1 ? 0 : (float) glyph.index / (glyph.count - 1);
                if (speed != 0) {
                    float shifted = t + glyph.time * speed;
                    shifted -= Mth.floor(shifted);
                    t = 1 - Math.abs(shifted * 2 - 1);
                }
                glyph.rgb = lerpRgb(from, to, t);
            };
        });

        ApiRegistry.registerEffect("shake", params -> {
            float intensity = params.getFloat("intensity", 1f);
            float speed = params.getFloat("speed", 20f);
            return glyph -> {
                int step = Mth.floor(glyph.time * speed);
                glyph.offsetX += (random(glyph.globalIndex, step, 1) * 2 - 1) * intensity;
                glyph.offsetY += (random(glyph.globalIndex, step, 2) * 2 - 1) * intensity;
            };
        });

        ApiRegistry.registerEffect("wave", params -> {
            float amplitude = params.getFloat("amplitude", 1.5f);
            float speed = params.getFloat("speed", 1f);
            float spread = params.getFloat("spread", 0.5f);
            return glyph -> glyph.offsetY += Mth.sin(glyph.time * speed * Mth.TWO_PI - glyph.index * spread) * amplitude;
        });

        ApiRegistry.registerEffect("bounce", params -> {
            float amplitude = params.getFloat("amplitude", 2f);
            float speed = params.getFloat("speed", 1.5f);
            float spread = params.getFloat("spread", 0.4f);
            return glyph -> glyph.offsetY -= Math.abs(Mth.sin(glyph.time * speed * Mth.PI - glyph.index * spread)) * amplitude;
        });

        ApiRegistry.registerEffect("pulse", params -> {
            float speed = params.getFloat("speed", 1f);
            float min = params.getFloat("min", 0.4f);
            return glyph -> glyph.alpha *= min + (1 - min) * (0.5f + 0.5f * Mth.sin(glyph.time * speed * Mth.TWO_PI));
        });

        ApiRegistry.registerEffect("blink", params -> {
            float speed = params.getFloat("speed", 2f);
            float min = params.getFloat("min", 0f);
            return glyph -> {
                float phase = glyph.time * speed;
                if (phase - Mth.floor(phase) >= 0.5f) {
                    glyph.alpha *= min;
                }
            };
        });

        ApiRegistry.registerEffect("glitch", params -> {
            float chance = params.getFloat("chance", 0.04f);
            float intensity = params.getFloat("intensity", 2f);
            float speed = params.getFloat("speed", 12f);
            return glyph -> {
                int step = Mth.floor(glyph.time * speed);
                if (random(glyph.globalIndex, step, 3) < chance) {
                    glyph.offsetX += (random(glyph.globalIndex, step, 4) * 2 - 1) * intensity;
                    glyph.offsetY += (random(glyph.globalIndex, step, 5) * 2 - 1) * intensity * 0.5f;
                    glyph.rgb = ~glyph.rgb & 0xFFFFFF;
                }
            };
        });

        ApiRegistry.registerEffect("typewriter", params -> {
            float speed = params.getFloat("speed", 25f);
            float delay = params.getFloat("delay", 0f);
            return glyph -> {
                if (glyph.globalIndex >= (glyph.shownTime - delay) * speed) {
                    glyph.visible = false;
                }
            };
        });

        ApiRegistry.registerEffect("cascade", params -> {
            float delay = params.getFloat("delay", 0.03f);
            float duration = Math.max(params.getFloat("duration", 0.3f), 0.001f);
            float offset = params.getFloat("offset", 4f);
            return glyph -> {
                float t = Mth.clamp((glyph.shownTime - glyph.globalIndex * delay) / duration, 0, 1);
                float eased = 1 - (1 - t) * (1 - t);
                glyph.alpha *= eased;
                glyph.offsetY += (1 - eased) * offset;
            };
        });
    }

    private static int lerpRgb(int from, int to, float t) {
        int r = (int) Mth.lerp(t, from >> 16 & 0xFF, to >> 16 & 0xFF);
        int g = (int) Mth.lerp(t, from >> 8 & 0xFF, to >> 8 & 0xFF);
        int b = (int) Mth.lerp(t, from & 0xFF, to & 0xFF);
        return r << 16 | g << 8 | b;
    }

    private static float random(int index, int step, int salt) {
        long h = index * 0x9E3779B97F4A7C15L + step * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 40) / (float) (1L << 24);
    }
}
