package org.bmp.displaymusic;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

import org.bmp.displaymusic.client.effect.BuiltinEffects;
import org.bmp.displaymusic.client.render.NowPlayingOverlay;
import org.bmp.displaymusic.config.DisplayMusicConfig;
import org.bmp.displaymusic.core.ApiRegistry;
import org.bmp.displaymusic.core.MusicTracker;
import org.bmp.displaymusic.core.TrackResolvers;
import org.bmp.displaymusic.core.VanillaStateProvider;

@Mod(value = DisplayMusic.MODID, dist = Dist.CLIENT)
public class DisplayMusic
{
    public static final String MODID = "displaymusic";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DisplayMusic(IEventBus modEventBus, ModContainer modContainer)
    {
        modContainer.registerConfig(ModConfig.Type.CLIENT, DisplayMusicConfig.SPEC);
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        BuiltinEffects.register();
        TrackResolvers.registerBuiltins();
        ApiRegistry.registerProvider(ResourceLocation.fromNamespaceAndPath(MODID, "vanilla_state"), new VanillaStateProvider(), true);

        modEventBus.addListener(this::clientSetup);
        modEventBus.addListener(ModConfigEvent.Loading.class, DisplayMusicConfig::onConfigEvent);
        modEventBus.addListener(ModConfigEvent.Reloading.class, DisplayMusicConfig::onConfigEvent);
        modEventBus.addListener(NowPlayingOverlay.INSTANCE::registerLayer);

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> MusicTracker.INSTANCE.tick());
        NeoForge.EVENT_BUS.addListener(PlayStreamingSourceEvent.class, MusicTracker.INSTANCE::onEngineEvent);
        NeoForge.EVENT_BUS.addListener(PlaySoundSourceEvent.class, MusicTracker.INSTANCE::onEngineEvent);
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> NowPlayingOverlay.INSTANCE.update());
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Post.class, NowPlayingOverlay.INSTANCE::onScreenRender);
    }

    private void clientSetup(final FMLClientSetupEvent event)
    {
        event.enqueueWork(() -> Minecraft.getInstance().getSoundManager().addListener(MusicTracker.INSTANCE));
    }
}
