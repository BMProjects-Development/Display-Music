package org.bmp.displaymusic.config;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.bmp.displaymusic.DisplayMusic;
import org.bmp.displaymusic.api.TrackSource;
import org.bmp.displaymusic.api.effect.EffectParams;
import org.bmp.displaymusic.api.effect.GlyphContext;
import org.bmp.displaymusic.api.effect.TextEffect;
import org.bmp.displaymusic.api.effect.TextEffectFactory;
import org.bmp.displaymusic.client.DisplayContext;
import org.bmp.displaymusic.config.ConfigEnums.Element;
import org.bmp.displaymusic.core.ApiRegistry;

/**
 * Значения конфига, которые нужно разобрать; пересобираются после каждой перезагрузки конфига или регистрации эффекта.
 */
public final class ConfigCache {
    public record ElementStyle(int rgb, boolean shadow, Style style, List<TextEffect> effects) {}

    /** Результат правила для экрана: контекст или {@code null} с {@code hidden = true}. */
    public record ScreenRule(Pattern pattern, @Nullable DisplayContext context) {}

    private static volatile ConfigCache instance;

    public final Map<Element, ElementStyle> styles = new EnumMap<>(Element.class);
    public final LayoutTemplate template;
    public final Map<ResourceLocation, String[]> trackNames = new HashMap<>();
    public final List<Pattern> hiddenScreens = new ArrayList<>();
    public final List<ScreenRule> screenRules = new ArrayList<>();
    public final Set<SoundSource> categories = EnumSet.noneOf(SoundSource.class);
    public final List<Pattern> ignoredSounds = new ArrayList<>();
    public final Map<TrackSource, ItemStack> icons = new EnumMap<>(TrackSource.class);
    public final int backgroundColor;
    public final int borderColor;
    private final int effectsVersion;

    private ConfigCache() {
        effectsVersion = ApiRegistry.effectsVersion();
        for (Element element : Element.values()) {
            styles.put(element, buildStyle(DisplayMusicConfig.STYLES.get(element)));
        }
        template = LayoutTemplate.parse(DisplayMusicConfig.LINES.get());

        for (String entry : DisplayMusicConfig.TRACK_NAMES.get()) {
            int eq = entry.indexOf('=');
            ResourceLocation id = eq > 0 ? ResourceLocation.tryParse(entry.substring(0, eq).trim()) : null;
            if (id == null) {
                DisplayMusic.LOGGER.warn("Ignoring malformed trackNames entry '{}'", entry);
                continue;
            }
            String value = entry.substring(eq + 1).trim();
            int bar = value.indexOf('|');
            trackNames.put(id, bar < 0
                    ? new String[] {"", value}
                    : new String[] {value.substring(0, bar).trim(), value.substring(bar + 1).trim()});
        }

        for (String entry : DisplayMusicConfig.HIDDEN_SCREENS.get()) {
            if (!entry.isBlank()) {
                hiddenScreens.add(wildcard(entry.trim()));
            }
        }
        for (String entry : DisplayMusicConfig.SCREEN_CONTEXTS.get()) {
            int eq = entry.lastIndexOf('=');
            if (eq <= 0) {
                continue;
            }
            String target = entry.substring(eq + 1).trim().toUpperCase(Locale.ROOT);
            DisplayContext context = null;
            if (!target.equals("HIDDEN")) {
                try {
                    context = DisplayContext.valueOf(target);
                } catch (IllegalArgumentException e) {
                    DisplayMusic.LOGGER.warn("Unknown context '{}' in screenContexts entry '{}'", target, entry);
                    continue;
                }
            }
            screenRules.add(new ScreenRule(wildcard(entry.substring(0, eq).trim()), context));
        }

        for (String entry : DisplayMusicConfig.TRACKED_CATEGORIES.get()) {
            try {
                categories.add(SoundSource.valueOf(entry.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                DisplayMusic.LOGGER.warn("Unknown sound category '{}' in trackedCategories", entry);
            }
        }
        for (String entry : DisplayMusicConfig.IGNORED_SOUNDS.get()) {
            if (!entry.isBlank()) {
                ignoredSounds.add(wildcard(entry.trim()));
            }
        }

        icons.put(TrackSource.MUSIC, item(DisplayMusicConfig.MUSIC_ICON.get()));
        icons.put(TrackSource.RECORD, item(DisplayMusicConfig.RECORD_ICON.get()));
        icons.put(TrackSource.CUSTOM, item(DisplayMusicConfig.CUSTOM_ICON.get()));

        backgroundColor = parseArgb(DisplayMusicConfig.BACKGROUND_COLOR.get());
        borderColor = parseArgb(DisplayMusicConfig.BORDER_COLOR.get());
    }

    public static ConfigCache get() {
        ConfigCache cache = instance;
        if (cache == null || cache.effectsVersion != ApiRegistry.effectsVersion()) {
            cache = new ConfigCache();
            instance = cache;
        }
        return cache;
    }

    public static void invalidate() {
        instance = null;
    }

    public boolean isIgnored(ResourceLocation eventId, @Nullable ResourceLocation soundId) {
        for (Pattern pattern : ignoredSounds) {
            if (pattern.matcher(eventId.toString()).matches() || soundId != null && pattern.matcher(soundId.toString()).matches()) {
                return true;
            }
        }
        return false;
    }

    private static ElementStyle buildStyle(DisplayMusicConfig.StyleValues values) {
        Integer rgb = EffectParams.parseRgb(values.color().get().length() > 7
                ? "#" + values.color().get().substring(values.color().get().length() - 6)
                : values.color().get());
        Style style = Style.EMPTY.withBold(values.bold().get()).withItalic(values.italic().get())
                .withUnderlined(values.underlined().get());
        List<TextEffect> effects = new ArrayList<>();
        for (String entry : values.effects().get()) {
            EffectParams params = EffectParams.parse(entry);
            if (params == null || params.id().equals("none")) {
                continue;
            }
            TextEffectFactory factory = ApiRegistry.effect(params.id());
            if (factory == null) {
                DisplayMusic.LOGGER.warn("Unknown text effect '{}', known effects: {}", params.id(), ApiRegistry.effectIds());
                continue;
            }
            try {
                effects.add(guard(entry, factory.create(params)));
            } catch (RuntimeException e) {
                DisplayMusic.LOGGER.warn("Failed to create text effect '{}'", entry, e);
            }
        }
        return new ElementStyle(rgb != null ? rgb : 0xFFFFFF, values.shadow().get(), style, List.copyOf(effects));
    }

    private static ItemStack item(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null || !BuiltInRegistries.ITEM.containsKey(location)) {
            return new ItemStack(Items.NOTE_BLOCK);
        }
        return new ItemStack(BuiltInRegistries.ITEM.get(location));
    }

    /** {@code #RRGGBB} или {@code #AARRGGBB}. */
    public static int parseArgb(String value) {
        String hex = value.startsWith("#") ? value.substring(1) : value;
        try {
            int parsed = (int) Long.parseLong(hex, 16);
            return hex.length() == 6 ? 0xFF000000 | parsed : parsed;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static Pattern wildcard(String glob) {
        StringBuilder regex = new StringBuilder();
        for (String part : glob.split("\\*", -1)) {
            if (!regex.isEmpty()) {
                regex.append(".*");
            }
            regex.append(Pattern.quote(part));
        }
        return Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE);
    }

    static TextEffect guard(String entry, TextEffect effect) {
        return new TextEffect() {
            private boolean disabled;

            @Override
            public void apply(GlyphContext glyph) {
                if (disabled) {
                    return;
                }
                int rgb = glyph.rgb;
                try {
                    effect.apply(glyph);
                } catch (RuntimeException e) {
                    disabled = true;
                    glyph.reset(rgb);
                    DisplayMusic.LOGGER.warn("Disabled text effect '{}' until reload", entry, e);
                }
            }
        };
    }
}
