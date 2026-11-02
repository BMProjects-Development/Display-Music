package org.bmp.displaymusic.api.effect;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * Параметры записи эффекта. Формат записи: {@code id} или {@code id:key=value,key=value}.
 */
public final class EffectParams {
    private final String id;
    private final Map<String, String> values;

    private EffectParams(String id, Map<String, String> values) {
        this.id = id;
        this.values = values;
    }

    public String id() {
        return id;
    }

    public Map<String, String> values() {
        return values;
    }

    @Nullable
    public String get(String key) {
        return values.get(key.toLowerCase(Locale.ROOT));
    }

    public String getString(String key, String fallback) {
        String value = get(key);
        return value != null ? value : fallback;
    }

    public float getFloat(String key, float fallback) {
        String value = get(key);
        if (value == null) {
            return fallback;
        }
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public boolean getBoolean(String key, boolean fallback) {
        String value = get(key);
        return value != null ? Boolean.parseBoolean(value) : fallback;
    }

    /** Читает {@code #RRGGBB} или {@code RRGGBB}. */
    public int getColor(String key, int fallback) {
        String value = get(key);
        Integer parsed = value != null ? parseRgb(value) : null;
        return parsed != null ? parsed : fallback;
    }

    @Nullable
    public static Integer parseRgb(String value) {
        String hex = value.startsWith("#") ? value.substring(1) : value;
        if (hex.length() != 6) {
            return null;
        }
        try {
            return Integer.parseUnsignedInt(hex, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * @return разобранные параметры или {@code null}, если запись пустая
     */
    @Nullable
    public static EffectParams parse(String entry) {
        String trimmed = entry.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        int colon = trimmed.indexOf(':');
        String id = (colon < 0 ? trimmed : trimmed.substring(0, colon)).trim().toLowerCase(Locale.ROOT);
        Map<String, String> values = new LinkedHashMap<>();
        if (colon >= 0) {
            for (String pair : trimmed.substring(colon + 1).split(",")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    values.put(pair.substring(0, eq).trim().toLowerCase(Locale.ROOT), pair.substring(eq + 1).trim());
                }
            }
        }
        return new EffectParams(id, values);
    }
}
