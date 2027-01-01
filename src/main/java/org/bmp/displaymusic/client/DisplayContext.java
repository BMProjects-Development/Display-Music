package org.bmp.displaymusic.client;

import java.util.Locale;

import org.bmp.displaymusic.config.ConfigEnums.Anchor;
import org.bmp.displaymusic.config.ConfigEnums.DisplayMode;

/**
 * Где сейчас находится игрок. У каждого контекста есть собственный раздел в конфиге.
 */
public enum DisplayContext {
    WORLD(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "In the world with no screen open."),
    CHAT(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "Chat is open."),
    INVENTORY(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "Inventory, chests, crafting tables, and other container screens (AbstractContainerScreen)."),
    PAUSE(true, true, DisplayMode.ALWAYS, Anchor.TOP_LEFT, "Pause menu (Esc)."),
    OPTIONS(false, true, DisplayMode.ALWAYS, Anchor.BOTTOM_LEFT, "OptionsScreen and its subscreens, both in the world and from the main menu."),
    DEATH(true, false, DisplayMode.POPUP, Anchor.TOP_LEFT, "Death screen."),
    OTHER(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "Any other screen open in the world (books, signs, or modded screens)."),
    TITLE_SCREEN(false, true, DisplayMode.ALWAYS, Anchor.TOP_LEFT, "Title screen."),
    MAIN_MENU(false, true, DisplayMode.ALWAYS, Anchor.TOP_LEFT, "Other screens outside the world, such as world selection, multiplayer, and mods."),
    LOADING(false, false, DisplayMode.POPUP, Anchor.BOTTOM_RIGHT, "Loading and connection screens only. Resource reload overlays are excluded.");

    /** True для контекстов, где загружен мир и действуют правила F1/F3. */
    public final boolean inWorld;
    public final boolean enabledByDefault;
    public final DisplayMode defaultMode;
    public final Anchor defaultAnchor;
    public final String description;

    DisplayContext(boolean inWorld, boolean enabledByDefault, DisplayMode defaultMode, Anchor defaultAnchor, String description) {
        this.inWorld = inWorld;
        this.enabledByDefault = enabledByDefault;
        this.defaultMode = defaultMode;
        this.defaultAnchor = defaultAnchor;
        this.description = description;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
