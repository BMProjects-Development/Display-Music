package org.bmp.displaymusic.client;

import java.util.Locale;

import org.bmp.displaymusic.config.ConfigEnums.Anchor;
import org.bmp.displaymusic.config.ConfigEnums.DisplayMode;

/**
 * Где сейчас находится игрок. У каждого контекста есть собственный раздел в конфиге.
 */
public enum DisplayContext {
    WORLD(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "В мире, без открытых экранов."),
    CHAT(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "Открыт чат."),
    INVENTORY(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "Инвентарь, сундуки, верстаки и любые экраны с контейнерами (AbstractContainerScreen)."),
    PAUSE(true, true, DisplayMode.ALWAYS, Anchor.TOP_LEFT, "Меню паузы (Esc)."),
    OPTIONS(false, true, DisplayMode.ALWAYS, Anchor.BOTTOM_LEFT, "Экраны настроек (OptionsScreen и его подэкраны), и в мире, и в главном меню."),
    DEATH(true, false, DisplayMode.POPUP, Anchor.TOP_LEFT, "Экран смерти."),
    OTHER(true, true, DisplayMode.POPUP, Anchor.TOP_LEFT, "Любой другой экран, открытый в мире (книги, таблички, экраны модов)."),
    TITLE_SCREEN(false, true, DisplayMode.ALWAYS, Anchor.TOP_LEFT, "Главное меню."),
    MAIN_MENU(false, true, DisplayMode.ALWAYS, Anchor.TOP_LEFT, "Прочие экраны вне мира: выбор мира, сетевая игра, моды и т.д."),
    LOADING(false, false, DisplayMode.POPUP, Anchor.BOTTOM_RIGHT, "Экраны загрузки и подключения, а также оверлей перезагрузки ресурсов.");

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
