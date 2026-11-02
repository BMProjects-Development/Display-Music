package org.bmp.displaymusic.client;

import java.util.regex.Pattern;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;

import org.bmp.displaymusic.config.ConfigCache;

/** Сопоставляет текущий экран с {@link DisplayContext}, следуя порядку, описанному в конфиге. */
public final class ContextResolver {
    private ContextResolver() {}

    /**
     * @return контекст или {@code null}, если оверлей нужно скрыть
     */
    @Nullable
    public static DisplayContext resolve(Minecraft mc) {
        if (mc.getOverlay() != null) {
            return DisplayContext.LOADING;
        }
        Screen screen = mc.screen;
        if (screen == null) {
            return mc.level != null ? DisplayContext.WORLD : null;
        }

        ConfigCache cache = ConfigCache.get();
        Class<?> type = screen.getClass();
        for (ConfigCache.ScreenRule rule : cache.screenRules) {
            if (matches(rule.pattern(), type)) {
                return rule.context();
            }
        }
        for (Pattern pattern : cache.hiddenScreens) {
            if (matches(pattern, type)) {
                return null;
            }
        }

        if (screen instanceof ReceivingLevelScreen || screen instanceof LevelLoadingScreen || screen instanceof ProgressScreen
                || screen instanceof GenericMessageScreen || screen instanceof ConnectScreen) {
            return DisplayContext.LOADING;
        }
        if (screen instanceof TitleScreen) {
            return DisplayContext.TITLE_SCREEN;
        }
        if (screen instanceof OptionsScreen || screen instanceof OptionsSubScreen) {
            return DisplayContext.OPTIONS;
        }
        if (mc.level == null) {
            return DisplayContext.MAIN_MENU;
        }
        if (screen instanceof DeathScreen) {
            return DisplayContext.DEATH;
        }
        if (screen instanceof PauseScreen) {
            return DisplayContext.PAUSE;
        }
        if (screen instanceof ChatScreen) {
            return DisplayContext.CHAT;
        }
        if (screen instanceof AbstractContainerScreen<?>) {
            return DisplayContext.INVENTORY;
        }
        return DisplayContext.OTHER;
    }

    private static boolean matches(Pattern pattern, Class<?> type) {
        return pattern.matcher(type.getName()).matches() || pattern.matcher(type.getSimpleName()).matches();
    }
}
