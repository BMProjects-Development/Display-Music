package org.bmp.displaymusic.core;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;

import org.bmp.displaymusic.DisplayMusic;
import org.bmp.displaymusic.api.SoundContext;
import org.bmp.displaymusic.api.TrackInfo;
import org.bmp.displaymusic.api.TrackResolver;
import org.bmp.displaymusic.api.TrackSource;
import org.bmp.displaymusic.config.ConfigCache;
import org.bmp.displaymusic.config.DisplayMusicConfig;

/** Цепочка резолверов и встроенные резолверы. */
public final class TrackResolvers {
    private TrackResolvers() {}

    public static void registerBuiltins() {
        ApiRegistry.registerResolver(id("config"), 1000, TrackResolvers::fromConfig);
        ApiRegistry.registerResolver(id("lang"), 500, TrackResolvers::fromLang);
        ApiRegistry.registerResolver(id("jukebox"), -100, JukeboxResolver.JUKEBOX);
        ApiRegistry.registerResolver(id("file_name"), -1000, TrackResolvers::fromFileName);
    }

    @Nullable
    public static TrackInfo resolve(SoundContext context) {
        for (ApiRegistry.RegisteredResolver registered : ApiRegistry.resolvers()) {
            try {
                TrackInfo info = registered.resolver().resolve(context);
                if (info != null) {
                    return info;
                }
            } catch (RuntimeException e) {
                DisplayMusic.LOGGER.error("Track resolver {} failed for {}", registered.id(), context.mostSpecificId(), e);
            }
        }
        return null;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(DisplayMusic.MODID, path);
    }

    private static TrackInfo.Builder base(SoundContext context, Component title) {
        return TrackInfo.builder(title).source(context.defaultSource()).id(context.mostSpecificId()).category(context.category());
    }

    @Nullable
    private static TrackInfo fromConfig(SoundContext context) {
        Map<ResourceLocation, String[]> names = ConfigCache.get().trackNames;
        String[] name = context.soundId() != null ? names.get(context.soundId()) : null;
        if (name == null) {
            name = names.get(context.eventId());
        }
        if (name == null) {
            return null;
        }
        TrackInfo jukebox = JukeboxResolver.JUKEBOX.resolve(context);
        return base(context, Component.literal(name[1])).author(Component.literal(name[0]))
                .source(jukebox != null ? TrackSource.RECORD : context.defaultSource())
                .icon(jukebox != null ? jukebox.icon() : ItemStack.EMPTY)
                .build();
    }

    /** Ключи {@code displaymusic.track.<namespace>.<путь через точки>.title/.author}, чтобы ресурспаки могли задавать названия треков. */
    @Nullable
    private static TrackInfo fromLang(SoundContext context) {
        for (ResourceLocation id : new ResourceLocation[] {context.soundId(), context.eventId()}) {
            if (id == null) {
                continue;
            }
            String key = "displaymusic.track." + id.getNamespace() + "." + id.getPath().replace('/', '.');
            if (I18n.exists(key + ".title")) {
                String authorKey = key + ".author";
                TrackInfo jukebox = JukeboxResolver.JUKEBOX.resolve(context);
                return base(context, Component.translatable(key + ".title"))
                        .author(I18n.exists(authorKey) ? Component.translatable(authorKey) : Component.empty())
                        .source(jukebox != null ? TrackSource.RECORD : context.defaultSource())
                        .icon(jukebox != null ? jukebox.icon() : ItemStack.EMPTY)
                        .build();
            }
        }
        return null;
    }

    @Nullable
    private static TrackInfo fromFileName(SoundContext context) {
        if (!DisplayMusicConfig.SHOW_UNKNOWN_TRACKS.get()) {
            return null;
        }
        ResourceLocation id = context.mostSpecificId();
        String path = id.getPath();
        String name = path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('.')) + 1);
        String authorKey = "displaymusic.author." + id.getNamespace();
        return base(context, Component.literal(prettify(name)))
                .author(I18n.exists(authorKey) ? Component.translatable(authorKey) : Component.empty())
                .build();
    }

    static String prettify(String name) {
        StringBuilder sb = new StringBuilder(name.length());
        boolean upper = true;
        for (char c : name.toCharArray()) {
            if (c == '_' || c == '-') {
                sb.append(' ');
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString().trim();
    }

    /** Называет пластинки по их {@link JukeboxSong}, что одинаково покрывает ванильные и модовые пластинки. */
    private static final class JukeboxResolver implements TrackResolver {
        static final JukeboxResolver JUKEBOX = new JukeboxResolver();

        @Nullable
        private Registry<JukeboxSong> cachedRegistry;
        private final Map<ResourceLocation, ResourceKey<JukeboxSong>> songsBySound = new HashMap<>();
        @Nullable
        private Map<ResourceKey<JukeboxSong>, Item> discs;

        @Nullable
        @Override
        public TrackInfo resolve(SoundContext context) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return null;
            }
            Registry<JukeboxSong> registry = mc.level.registryAccess().registry(Registries.JUKEBOX_SONG).orElse(null);
            if (registry == null) {
                return null;
            }
            if (registry != cachedRegistry) {
                cachedRegistry = registry;
                songsBySound.clear();
                for (Map.Entry<ResourceKey<JukeboxSong>, JukeboxSong> entry : registry.entrySet()) {
                    songsBySound.putIfAbsent(entry.getValue().soundEvent().value().getLocation(), entry.getKey());
                }
            }
            ResourceKey<JukeboxSong> key = songsBySound.get(context.eventId());
            JukeboxSong song = key != null ? registry.get(key) : null;
            if (song == null) {
                return null;
            }
            // Ванильные описания выглядят как "C418 - cat".
            String description = song.description().getString();
            int separator = description.indexOf(" - ");
            Component author = separator > 0 ? Component.literal(description.substring(0, separator).trim()) : Component.empty();
            Component title = separator > 0 ? Component.literal(description.substring(separator + 3).trim()) : song.description();
            Item disc = discs().get(key);
            return base(context, title).author(author).source(TrackSource.RECORD)
                    .icon(disc != null ? new ItemStack(disc) : ItemStack.EMPTY)
                    .build();
        }

        private Map<ResourceKey<JukeboxSong>, Item> discs() {
            if (discs == null) {
                discs = new HashMap<>();
                for (Item item : BuiltInRegistries.ITEM) {
                    JukeboxPlayable playable = item.components().get(DataComponents.JUKEBOX_PLAYABLE);
                    if (playable != null) {
                        discs.putIfAbsent(playable.song().key(), item);
                    }
                }
                DisplayMusic.LOGGER.debug("Found {} music discs", discs.size());
            }
            return discs;
        }
    }
}
