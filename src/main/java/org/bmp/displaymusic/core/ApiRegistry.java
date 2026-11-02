package org.bmp.displaymusic.core;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.Nullable;

import net.minecraft.resources.ResourceLocation;

import org.bmp.displaymusic.api.MusicProvider;
import org.bmp.displaymusic.api.TrackResolver;
import org.bmp.displaymusic.api.effect.TextEffectFactory;

/**
 * Потокобезопасное хранилище для {@link org.bmp.displaymusic.api.DisplayMusicApi}
 * моды могут регистрироваться из параллельных конструкторов модов.
 */
public final class ApiRegistry {
    public record RegisteredResolver(ResourceLocation id, int priority, TrackResolver resolver) {}

    public record RegisteredProvider(ResourceLocation id, MusicProvider provider, boolean builtin) {}

    private static final Map<String, TextEffectFactory> EFFECTS = new ConcurrentHashMap<>();
    private static final AtomicInteger EFFECTS_VERSION = new AtomicInteger();
    private static final List<RegisteredResolver> RESOLVERS = new CopyOnWriteArrayList<>();
    private static volatile List<RegisteredResolver> sortedResolvers = List.of();
    private static final List<RegisteredProvider> PROVIDERS = new CopyOnWriteArrayList<>();

    private ApiRegistry() {}

    public static void registerEffect(String id, TextEffectFactory factory) {
        EFFECTS.put(id.toLowerCase(Locale.ROOT), factory);
        EFFECTS_VERSION.incrementAndGet();
    }

    @Nullable
    public static TextEffectFactory effect(String id) {
        return EFFECTS.get(id);
    }

    public static java.util.Set<String> effectIds() {
        return java.util.Collections.unmodifiableSet(EFFECTS.keySet());
    }

    public static int effectsVersion() {
        return EFFECTS_VERSION.get();
    }

    public static synchronized void registerResolver(ResourceLocation id, int priority, TrackResolver resolver) {
        RESOLVERS.removeIf(r -> r.id().equals(id));
        RESOLVERS.add(new RegisteredResolver(id, priority, resolver));
        sortedResolvers = RESOLVERS.stream()
                .sorted(Comparator.comparingInt(RegisteredResolver::priority).reversed())
                .toList();
    }

    public static List<RegisteredResolver> resolvers() {
        return sortedResolvers;
    }

    public static synchronized void registerProvider(ResourceLocation id, MusicProvider provider, boolean builtin) {
        PROVIDERS.removeIf(p -> p.id().equals(id));
        PROVIDERS.add(new RegisteredProvider(id, provider, builtin));
    }

    public static List<RegisteredProvider> providers() {
        return PROVIDERS;
    }
}
