package org.bmp.displaymusic.config;

import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.util.Mth;

/** Перечисления, используемые в конфиге. */
public final class ConfigEnums {
    private ConfigEnums() {}

    public enum Anchor {
        TOP_LEFT(-1, -1), TOP_CENTER(0, -1), TOP_RIGHT(1, -1),
        CENTER_LEFT(-1, 0), CENTER(0, 0), CENTER_RIGHT(1, 0),
        BOTTOM_LEFT(-1, 1), BOTTOM_CENTER(0, 1), BOTTOM_RIGHT(1, 1);

        /** -1 слева, 0 по центру, 1 справа. */
        public final int horizontal;
        /** -1 сверху, 0 по центру, 1 снизу. */
        public final int vertical;

        Anchor(int horizontal, int vertical) {
            this.horizontal = horizontal;
            this.vertical = vertical;
        }
    }

    public enum DisplayMode {
        /** Показывается в течение {@code popupDurationSeconds} после начала трека. */
        POPUP,
        /** Показывается, пока играет трек. */
        ALWAYS
    }

    public enum SlideDirection {
        AUTO, LEFT, RIGHT, UP, DOWN
    }

    public enum TextAlign {
        AUTO, LEFT, CENTER, RIGHT
    }

    /** Все кривые «ease-out»: быстрое начало, мягкое завершение. */
    public enum Easing {
        LINEAR, SINE, QUAD, CUBIC, QUART, EXPO, BACK, ELASTIC, BOUNCE;

        public float apply(float t) {
            t = Mth.clamp(t, 0, 1);
            return switch (this) {
                case LINEAR -> t;
                case SINE -> Mth.sin(t * Mth.HALF_PI);
                case QUAD -> 1 - (1 - t) * (1 - t);
                case CUBIC -> 1 - (float) Math.pow(1 - t, 3);
                case QUART -> 1 - (float) Math.pow(1 - t, 4);
                case EXPO -> t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
                case BACK -> {
                    float c1 = 1.70158f;
                    float c3 = c1 + 1;
                    yield 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
                }
                case ELASTIC -> t <= 0 ? 0 : t >= 1 ? 1
                        : (float) (Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
                case BOUNCE -> bounce(t);
            };
        }

        private static float bounce(float t) {
            float n1 = 7.5625f;
            float d1 = 2.75f;
            if (t < 1 / d1) {
                return n1 * t * t;
            } else if (t < 2 / d1) {
                t -= 1.5f / d1;
                return n1 * t * t + 0.75f;
            } else if (t < 2.5f / d1) {
                t -= 2.25f / d1;
                return n1 * t * t + 0.9375f;
            }
            t -= 2.625f / d1;
            return n1 * t * t + 0.984375f;
        }
    }

    /** Части текста оверлея, у каждой свой стиль. */
    public enum Element {
        TITLE("trackTitle"), AUTHOR("trackAuthor"), SOURCE("trackSource"), TEXT("plainText");

        /** Имя раздела в {@code [style]}. */
        public final String configKey;

        Element(String configKey) {
            this.configKey = configKey;
        }

        /** Имя плейсхолдера, используемое в {@code layout.lines}. */
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        @Nullable
        public static Element byPlaceholder(String name) {
            for (Element element : values()) {
                if (element != TEXT && element.key().equalsIgnoreCase(name)) {
                    return element;
                }
            }
            return null;
        }
    }
}
