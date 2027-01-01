package org.bmp.displaymusic.core;

import com.electronwill.nightconfig.core.CommentedConfig;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundSource;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.TestConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.common.NeoForge;
import org.bmp.displaymusic.api.*;
import org.bmp.displaymusic.api.event.TrackStartEvent;
import org.bmp.displaymusic.client.ContextResolver;
import org.bmp.displaymusic.client.DisplayContext;
import org.bmp.displaymusic.config.ConfigCache;
import org.bmp.displaymusic.config.DisplayMusicConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TrackerTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        try (var mods = mockStatic(LoadingModList.class)) {
            mods.when(LoadingModList::get).thenReturn(mock(LoadingModList.class));
            Bootstrap.bootStrap();
        }
        TrackResolvers.registerBuiltins();
        NeoForge.EVENT_BUS.start();
    }

    private static TrackInfo info(String title) {
        return TrackInfo.of("Test", title, TrackSource.CUSTOM);
    }

    @Test
    void durations() {
        for (long invalid : new long[]{-1, 0}) {
            assertThrows(IllegalArgumentException.class, () -> DisplayMusicApi.showTrack(null, invalid));
        }
        for (long duration : new long[]{1, 5000, Long.MAX_VALUE}) {
            ActiveTrack track = new ActiveTrack("key", info("timed"), null, null, 100);
            track.durationMillis = duration;
            assertFalse(track.expired(100 + duration - 1));
            assertTrue(track.expired(100 + duration));
        }
    }

    @Test
    void showTrackExpiresOnTick() {
        try (var clock = mockStatic(Util.class, CALLS_REAL_METHODS)) {
            clock.when(Util::getMillis).thenReturn(100L);
            TrackInfo timed = info("timed");
            DisplayMusicApi.showTrack(timed, 1);
            MusicTracker.INSTANCE.tick();
            assertEquals(List.of(timed), DisplayMusicApi.getActiveTracks());
            clock.when(Util::getMillis).thenReturn(101L);
            MusicTracker.INSTANCE.tick();
            assertTrue(DisplayMusicApi.getActiveTracks().isEmpty());
        }
    }

    @BeforeEach
    void setup() {
        CommentedConfig config = CommentedConfig.inMemory();
        DisplayMusicConfig.SPEC.correct(config);
        DisplayMusicConfig.SPEC.acceptConfig(TestConfig.inMemory(config));
        DisplayMusicConfig.HIDE_WHEN_MUTED.set(false);
        ConfigCache.invalidate();
    }

    @AfterEach
    void cleanup() {
        DisplayMusicConfig.SPEC.acceptConfig(null);
    }

    @Test
    void reapplySettingsWithoutRestartingSound() {
        try (var client = mockStatic(Minecraft.class)) {
            Minecraft mc = mock(Minecraft.class);
            client.when(Minecraft::getInstance).thenReturn(mc);
            SoundManager manager = mock(SoundManager.class);
            when(mc.getSoundManager()).thenReturn(manager);
            DisplayMusicConfig.TRACKED_CATEGORIES.set(List.of("MASTER"));
            DisplayMusicConfig.TRACK_NAMES.set(List.of("test:music=First"));
            SoundInstance sound = mock(SoundInstance.class);
            Sound file = mock(Sound.class);
            when(sound.getSound()).thenReturn(file);
            when(sound.getSource()).thenReturn(SoundSource.MASTER);
            when(sound.getLocation()).thenReturn(ResourceLocation.parse("test:music"));
            when(manager.isActive(sound)).thenReturn(true);
            MusicTracker tracker = MusicTracker.INSTANCE;
            DisplayMusicApi.offerSound(sound);
            tracker.tick();
            assertEquals("First", DisplayMusicApi.getCurrentTrack().title().getString());
            DisplayMusicConfig.TRACK_NAMES.set(List.of("test:music=Second"));
            reload();
            assertEquals("Second", DisplayMusicApi.getCurrentTrack().title().getString());
            DisplayMusicConfig.IGNORED_SOUNDS.set(List.of("test:music"));
            reload();
            assertNull(DisplayMusicApi.getCurrentTrack());
            DisplayMusicConfig.IGNORED_SOUNDS.set(List.of());
            reload();
            assertEquals("Second", DisplayMusicApi.getCurrentTrack().title().getString());
            DisplayMusicConfig.TRACKED_CATEGORIES.set(List.of("MUSIC"));
            reload();
            assertTrue(DisplayMusicApi.getActiveTracks().isEmpty());
        }
    }

    private static void reload() {
        ModConfig config = mock(ModConfig.class);
        when(config.getSpec()).thenReturn(DisplayMusicConfig.SPEC);
        DisplayMusicConfig.onConfigEvent(new ModConfigEvent.Reloading(config));
        MusicTracker.INSTANCE.tick();
    }

    @Test
    void vanillaNoticeRequiresVisibleRecord() throws ReflectiveOperationException {
        try (var client = mockStatic(Minecraft.class);
                var contexts = mockStatic(ContextResolver.class)) {
            Minecraft mc = mock(Minecraft.class);
            client.when(Minecraft::getInstance).thenReturn(mc);
            var gui = mock(Gui.class);
            var field = Minecraft.class.getDeclaredField("gui");
            field.setAccessible(true);
            field.set(mc, gui);
            gui.overlayMessageString = Component.translatable("record.nowPlaying");
            gui.overlayMessageTime = 60;
            MusicTracker.INSTANCE.tick();
            assertEquals(60, gui.overlayMessageTime);
            var record = TrackInfo.of("Test", "Disc", TrackSource.RECORD);
            Consumer<TrackStartEvent> cancel = event -> event.setCanceled(true);
            NeoForge.EVENT_BUS.addListener(TrackStartEvent.class, cancel);
            try {
                DisplayMusicApi.startTrack("disc", record, () -> true);
                MusicTracker.INSTANCE.tick();
                assertNull(DisplayMusicApi.getCurrentTrack());
                assertEquals(60, gui.overlayMessageTime);
            } finally {
                NeoForge.EVENT_BUS.unregister(cancel);
            }
            DisplayMusicApi.startTrack("disc", record, () -> true);
            MusicTracker.INSTANCE.tick();
            assertEquals(60, gui.overlayMessageTime);
            contexts.when(() -> ContextResolver.resolve(mc))
                    .thenReturn(DisplayContext.WORLD);
            MusicTracker.INSTANCE.tick();
            assertEquals(0, gui.overlayMessageTime);
        } finally {
            DisplayMusicApi.stopTrack("disc");
            MusicTracker.INSTANCE.tick();
        }
    }

    @Test
    void publicApiAndProviderLifecycle() {
        TrackInfo good = info("good"), broken = info("broken"), canceled = info("cancel");
        TrackInfo original = info("original"), renamed = info("renamed");
        AtomicInteger starts = new AtomicInteger();
        Consumer<TrackStartEvent> listener = event -> {
            if (event.getInfo() == canceled) {
                event.setCanceled(true);
                starts.incrementAndGet();
            } else if (event.getInfo().equals(original)) {
                event.setInfo(renamed);
                starts.incrementAndGet();
            }
        };
        NeoForge.EVENT_BUS.addListener(TrackStartEvent.class, listener);
        ResourceLocation id = ResourceLocation.parse("test:provider");
        boolean[] reporting = {true};
        DisplayMusicApi.registerProvider(id, sink -> {
            if (reporting[0]) {
                sink.report("cancel", canceled);
                sink.report("rename", info("original"));
            }
        });
        try {
            DisplayMusicApi.startTrack("broken", broken, () -> { throw new IllegalStateException(); });
            DisplayMusicApi.startTrack("good", good, () -> true);
            for (int i = 0; i < 100; i++) {
                MusicTracker.INSTANCE.tick();
                assertEquals(List.of(good, renamed), DisplayMusicApi.getActiveTracks());
            }
            assertEquals(2, starts.get());
            reporting[0] = false;
            MusicTracker.INSTANCE.tick();
            assertEquals(List.of(good), DisplayMusicApi.getActiveTracks());
            reporting[0] = true;
            MusicTracker.INSTANCE.tick();
            assertEquals(4, starts.get());
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
            DisplayMusicApi.registerProvider(id, sink -> {});
            DisplayMusicApi.stopTrack("good");
            MusicTracker.INSTANCE.tick();
        }
    }

    @Test
    void invalidProviderUpdateDoesNotBreakTick() {
        ResourceLocation id = ResourceLocation.parse("test:invalid_update");
        TrackInfo track = info("valid");
        AtomicInteger ticks = new AtomicInteger();
        DisplayMusicApi.registerProvider(id, sink -> {
            sink.report("track", ticks.incrementAndGet() == 2 ? null : track);
        });
        try {
            MusicTracker.INSTANCE.tick();
            assertEquals(List.of(track), DisplayMusicApi.getActiveTracks());
            MusicTracker.INSTANCE.tick();
            assertTrue(DisplayMusicApi.getActiveTracks().isEmpty());
            MusicTracker.INSTANCE.tick();
            assertEquals(List.of(track), DisplayMusicApi.getActiveTracks());
        } finally {
            DisplayMusicApi.registerProvider(id, sink -> {});
            MusicTracker.INSTANCE.tick();
        }
    }


    @Test
    void invalidCustomUpdateKeepsPreviousTrack() {
        TrackInfo track = info("valid");
        try {
            DisplayMusicApi.startTrack("custom", track, () -> true);
            MusicTracker.INSTANCE.tick();
            DisplayMusicApi.startTrack("custom", null, () -> false);
            MusicTracker.INSTANCE.tick();
            assertEquals(List.of(track), DisplayMusicApi.getActiveTracks());
        } finally {
            DisplayMusicApi.stopTrack("custom");
            MusicTracker.INSTANCE.tick();
        }
    }
}
