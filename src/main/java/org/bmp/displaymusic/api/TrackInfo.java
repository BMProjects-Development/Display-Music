package org.bmp.displaymusic.api;

import java.util.Objects;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Всё, что оверлею нужно знать о треке.
 *
 * @param title название трека, никогда не пустое
 * @param author автор или {@link Component#empty()}, если он неизвестен
 * @param source откуда взят трек
 * @param id id звукового файла или звукового события, используется для переопределений в конфиге и отладки
 * @param icon предмет, выводимый рядом с текстом; {@link ItemStack#EMPTY} означает иконку по умолчанию из конфига
 * @param category категория звука, по которой трек скрывается при её выключении {@code null} проверяет только общую громкость
 */
public record TrackInfo(Component title, Component author, TrackSource source, @Nullable ResourceLocation id, ItemStack icon,
        @Nullable SoundSource category) {

    public TrackInfo {
        Objects.requireNonNull(title, "title");
        author = author == null ? Component.empty() : author;
        source = source == null ? TrackSource.CUSTOM : source;
        icon = icon == null ? ItemStack.EMPTY : icon;
    }

    public boolean hasAuthor() {
        return !author.getString().isBlank();
    }

    public TrackInfo withTitle(Component title) {
        return new TrackInfo(title, author, source, id, icon, category);
    }

    public TrackInfo withAuthor(Component author) {
        return new TrackInfo(title, author, source, id, icon, category);
    }

    public TrackInfo withIcon(ItemStack icon) {
        return new TrackInfo(title, author, source, id, icon, category);
    }

    public static TrackInfo of(String author, String title, TrackSource source) {
        return builder(Component.literal(title)).author(Component.literal(author)).source(source).build();
    }

    public static Builder builder(Component title) {
        return new Builder(title);
    }

    public static final class Builder {
        private final Component title;
        private Component author = Component.empty();
        private TrackSource source = TrackSource.CUSTOM;
        @Nullable
        private ResourceLocation id;
        private ItemStack icon = ItemStack.EMPTY;
        @Nullable
        private SoundSource category;

        private Builder(Component title) {
            this.title = title;
        }

        public Builder author(Component author) {
            this.author = author;
            return this;
        }

        public Builder source(TrackSource source) {
            this.source = source;
            return this;
        }

        public Builder id(@Nullable ResourceLocation id) {
            this.id = id;
            return this;
        }

        public Builder icon(ItemStack icon) {
            this.icon = icon;
            return this;
        }

        public Builder category(@Nullable SoundSource category) {
            this.category = category;
            return this;
        }

        public TrackInfo build() {
            return new TrackInfo(title, author, source, id, icon, category);
        }
    }
}
