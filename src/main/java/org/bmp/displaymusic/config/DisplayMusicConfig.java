package org.bmp.displaymusic.config;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import org.bmp.displaymusic.DisplayMusic;
import org.bmp.displaymusic.client.DisplayContext;
import org.bmp.displaymusic.config.ConfigEnums.Anchor;
import org.bmp.displaymusic.config.ConfigEnums.DisplayMode;
import org.bmp.displaymusic.config.ConfigEnums.Easing;
import org.bmp.displaymusic.config.ConfigEnums.Element;
import org.bmp.displaymusic.config.ConfigEnums.SlideDirection;
import org.bmp.displaymusic.config.ConfigEnums.TextAlign;

/**
 * Клиентский конфиг, файл {@code config/displaymusic-client.toml}. Изменения, внесённые в файл или на экране конфига в игре,
 * применяются без перезапуска.
 */
public final class DisplayMusicConfig {
    private static final Pattern ARGB = Pattern.compile("#?[0-9a-fA-F]{6}([0-9a-fA-F]{2})?");
    private static final Predicate<Object> IS_COLOR = o -> o instanceof String s && ARGB.matcher(s).matches();
    private static final Predicate<Object> IS_STRING = o -> o instanceof String;

    public record StyleValues(ModConfigSpec.ConfigValue<String> color, ModConfigSpec.ConfigValue<List<? extends String>> effects,
            ModConfigSpec.BooleanValue shadow, ModConfigSpec.BooleanValue bold, ModConfigSpec.BooleanValue italic,
            ModConfigSpec.BooleanValue underlined) {}

    public record ContextValues(ModConfigSpec.BooleanValue enabled, ModConfigSpec.EnumValue<DisplayMode> mode,
            ModConfigSpec.EnumValue<Anchor> anchor, ModConfigSpec.IntValue offsetX, ModConfigSpec.IntValue offsetY,
            ModConfigSpec.DoubleValue scale) {}

    // основное
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.DoubleValue POPUP_DURATION;
    public static final ModConfigSpec.BooleanValue REPLAY_ON_CONTEXT_CHANGE;
    public static final ModConfigSpec.BooleanValue HIDE_VANILLA_RECORD_MESSAGE;

    // видимость
    public static final ModConfigSpec.BooleanValue HIDE_WHEN_HUD_HIDDEN;
    public static final ModConfigSpec.BooleanValue HIDE_WHEN_DEBUG_SCREEN;
    public static final ModConfigSpec.BooleanValue HIDE_WHEN_MUTED;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HIDDEN_SCREENS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SCREEN_CONTEXTS;

    // источники
    public static final ModConfigSpec.BooleanValue SHOW_MUSIC;
    public static final ModConfigSpec.BooleanValue SHOW_RECORDS;
    public static final ModConfigSpec.BooleanValue SHOW_CUSTOM;
    public static final ModConfigSpec.BooleanValue SHOW_UNKNOWN_TRACKS;
    public static final ModConfigSpec.BooleanValue RECORDS_OVERRIDE_MUSIC;
    public static final ModConfigSpec.DoubleValue RECORD_MAX_DISTANCE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TRACKED_CATEGORIES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_SOUNDS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TRACK_NAMES;

    // обнаружение
    public static final ModConfigSpec.BooleanValue USE_SOUND_LISTENER;
    public static final ModConfigSpec.BooleanValue USE_ENGINE_EVENTS;
    public static final ModConfigSpec.BooleanValue USE_STATE_POLLING;
    public static final ModConfigSpec.BooleanValue USE_API_PROVIDERS;
    public static final ModConfigSpec.BooleanValue VERIFY_WITH_SOUND_MANAGER;
    public static final ModConfigSpec.IntValue UNVERIFIED_TIMEOUT;

    // анимация
    public static final ModConfigSpec.BooleanValue ANIM_FADE;
    public static final ModConfigSpec.BooleanValue ANIM_SLIDE;
    public static final ModConfigSpec.BooleanValue ANIM_SCALE;
    public static final ModConfigSpec.IntValue FADE_IN_MS;
    public static final ModConfigSpec.IntValue FADE_OUT_MS;
    public static final ModConfigSpec.EnumValue<Easing> EASING_IN;
    public static final ModConfigSpec.EnumValue<Easing> EASING_OUT;
    public static final ModConfigSpec.EnumValue<SlideDirection> SLIDE_DIRECTION;
    public static final ModConfigSpec.IntValue SLIDE_DISTANCE;

    // компоновка
    public static final ModConfigSpec.ConfigValue<List<? extends String>> LINES;
    public static final ModConfigSpec.EnumValue<TextAlign> TEXT_ALIGN;
    public static final ModConfigSpec.BooleanValue SHOW_ICON;
    public static final ModConfigSpec.ConfigValue<String> MUSIC_ICON;
    public static final ModConfigSpec.ConfigValue<String> RECORD_ICON;
    public static final ModConfigSpec.ConfigValue<String> CUSTOM_ICON;
    public static final ModConfigSpec.IntValue PADDING;
    public static final ModConfigSpec.IntValue LINE_SPACING;
    public static final ModConfigSpec.IntValue ICON_GAP;
    public static final ModConfigSpec.IntValue MIN_WIDTH;
    public static final ModConfigSpec.BooleanValue BACKGROUND;
    public static final ModConfigSpec.ConfigValue<String> BACKGROUND_COLOR;
    public static final ModConfigSpec.ConfigValue<String> BORDER_COLOR;

    public static final Map<Element, StyleValues> STYLES = new EnumMap<>(Element.class);
    public static final Map<DisplayContext, ContextValues> CONTEXTS = new EnumMap<>(DisplayContext.class);

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Основные настройки.").push("general");
        ENABLED = b.comment("Главный выключатель отображения названия музыки.")
                .define("enabled", true);
        POPUP_DURATION = b.comment("Сколько секунд показывается название в контекстах с mode = POPUP (не считая анимации).")
                .defineInRange("popupDurationSeconds", 6.0, 0.5, 600.0);
        REPLAY_ON_CONTEXT_CHANGE = b.comment(
                "Если true: при переходе в контекст с mode = POPUP (например, закрыли меню паузы и вернулись в мир)",
                "название показывается заново на popupDurationSeconds, даже если трек уже давно играет.")
                .define("replayPopupOnContextChange", false);
        HIDE_VANILLA_RECORD_MESSAGE = b.comment(
                "Скрывать ванильную надпись \"Сейчас играет: ...\" над хотбаром при запуске пластинки,",
                "чтобы она не дублировала оверлей. Работает только если showRecords = true и контекст world включён.")
                .define("hideVanillaRecordMessage", true);
        b.pop();

        b.comment(
                "Логика скрытия. Название показывается, только если выполнены ВСЕ условия:",
                "  1. general.enabled = true;",
                "  2. сейчас играет трек из включённого источника (см. [sources]) и его категория звука не заглушена;",
                "  3. текущий контекст не скрыт правилами hiddenScreens / screenContexts;",
                "  4. в секции текущего контекста (см. [contexts.*]) enabled = true;",
                "  5. для контекстов в мире: не нажат F1 (hideWhenHudHidden) и не открыт F3 (hideWhenDebugScreen);",
                "  6. для mode = POPUP: с момента появления трека прошло меньше popupDurationSeconds.",
                "Порядок определения контекста: правила screenContexts -> hiddenScreens -> встроенные правила",
                "(экран загрузки -> главное меню -> настройки -> вне мира -> смерть -> пауза -> чат -> инвентарь -> прочее).")
                .push("visibility");
        HIDE_WHEN_HUD_HIDDEN = b.comment("Скрывать в мире, когда интерфейс спрятан клавишей F1.")
                .define("hideWhenHudHidden", true);
        HIDE_WHEN_DEBUG_SCREEN = b.comment("Скрывать в мире, когда открыт экран отладки F3.")
                .define("hideWhenDebugScreen", true);
        HIDE_WHEN_MUTED = b.comment(
                "Не показывать трек, если громкость \"Общая\" или громкость его категории равна 0",
                "(для фоновой музыки: \"Музыка\", для пластинок: \"Музыкальные блоки\").",
                "Выключенная музыка = нет названия.")
                .define("hideWhenSoundMuted", true);
        HIDDEN_SCREENS = b.comment(
                "Экраны, на которых название не показывается никогда. Полное или короткое имя класса,",
                "можно использовать * как шаблон. Пример: [\"net.minecraft.client.gui.screens.inventory.BookViewScreen\", \"*JeiScreen\"]")
                .defineListAllowEmpty("hiddenScreens", List.of(), () -> "", IS_STRING);
        SCREEN_CONTEXTS = b.comment(
                "Привязка экранов к контекстам: \"<класс или шаблон>=<контекст>\".",
                "Контексты: " + contextList() + ", а также HIDDEN (скрыть).",
                "Нужно, когда мод открывает свой экран и вы хотите, чтобы он вёл себя как, например, меню паузы.",
                "Пример: [\"com.example.MyMenuScreen=PAUSE\", \"*QuestScreen=HIDDEN\"]")
                .defineListAllowEmpty("screenContexts", List.of(), () -> "", IS_STRING);
        b.pop();

        b.comment("Что считается музыкой.").push("sources");
        SHOW_MUSIC = b.comment("Показывать фоновую музыку игры (меню, мир, Незер, Энд, творческий режим...).")
                .define("showMusic", true);
        SHOW_RECORDS = b.comment("Показывать пластинки в проигрывателях (автор и название берутся из самой пластинки).")
                .define("showRecords", true);
        SHOW_CUSTOM = b.comment("Показывать треки других модов, добавленные через API, и звуки из дополнительных категорий.")
                .define("showCustom", true);
        SHOW_UNKNOWN_TRACKS = b.comment(
                "Показывать треки без известного названия. Название тогда строится из имени файла",
                "(music/game/sweden -> \"Sweden\"). Если false, такие треки игнорируются.")
                .define("showUnknownTracks", true);
        RECORDS_OVERRIDE_MUSIC = b.comment("Если одновременно играют пластинка и фоновая музыка, показывать пластинку.")
                .define("recordsOverrideMusic", true);
        RECORD_MAX_DISTANCE = b.comment(
                "Максимальное расстояние до проигрывателя в блоках. 0 = слышимость самого звука (у пластинок 64 блока).")
                .defineInRange("recordMaxDistance", 0.0, 0.0, 1024.0);
        TRACKED_CATEGORIES = b.comment(
                "Категории звуков, которые отслеживаются: MASTER, MUSIC, RECORDS, WEATHER, BLOCKS, HOSTILE, NEUTRAL,",
                "PLAYERS, AMBIENT, VOICE. Добавьте, например, AMBIENT, если какой-то мод играет музыку в этой категории.")
                .defineListAllowEmpty("trackedCategories", List.of("MUSIC", "RECORDS"), () -> "MUSIC", IS_STRING);
        IGNORED_SOUNDS = b.comment(
                "Звуки, которые никогда не показываются. Id события или файла, поддерживается *.",
                "Пример: [\"minecraft:music.menu\", \"somemod:music/*\"]")
                .defineListAllowEmpty("ignoredSounds", List.of(), () -> "", IS_STRING);
        TRACK_NAMES = b.comment(
                "Свои названия треков, приоритетнее всего остального. Формат: \"<id>=<Автор>|<Название>\" или \"<id>=<Название>\".",
                "id: файл звука (minecraft:music/game/sweden) или событие (minecraft:music_disc.cat).",
                "Пример: [\"minecraft:music/game/sweden=C418|Sweden (любимая)\"]",
                "Названия можно задавать и ресурспаком: ключи displaymusic.track.<namespace>.<путь через точки>.title / .author.")
                .defineListAllowEmpty("trackNames", List.of(), () -> "", IS_STRING);
        b.pop();

        b.comment(
                "Как мод узнаёт о музыке. Источники работают одновременно и дополняют друг друга, дубликаты отсекаются.",
                "Если какой-то мод заменяет звуковой движок или менеджер музыки, отключите неработающие способы",
                "или положитесь на API: такой мод может сам сообщать о треках через DisplayMusicApi.")
                .push("detection");
        USE_SOUND_LISTENER = b.comment("Слушатель SoundManager (как у субтитров). Срабатывает при каждом запуске звука.")
                .define("useSoundListener", true);
        USE_ENGINE_EVENTS = b.comment("События NeoForge PlayStreamingSourceEvent / PlaySoundSourceEvent от звукового движка.")
                .define("useEngineEvents", true);
        USE_STATE_POLLING = b.comment(
                "Каждый тик опрашивать текущий трек MusicManager и играющие проигрыватели LevelRenderer.",
                "Работает, даже если мод запускает музыку в обход событий.")
                .define("useStatePolling", true);
        USE_API_PROVIDERS = b.comment("Опрашивать обработчики музыки, зарегистрированные другими модами через API.")
                .define("useApiProviders", true);
        VERIFY_WITH_SOUND_MANAGER = b.comment(
                "Проверять через SoundManager.isActive, что звук ещё играет. Отключите, если звуковой движок заменён",
                "модом и isActive всегда возвращает false: тогда трек считается играющим, пока его видит опрос",
                "(useStatePolling) или пока не истечёт unverifiedTrackTimeoutSeconds.")
                .define("verifyWithSoundManager", true);
        UNVERIFIED_TIMEOUT = b.comment(
                "Только при verifyWithSoundManager = false: сколько секунд держать трек, который видели лишь события",
                "(без опроса). 0 = до появления другого трека.")
                .defineInRange("unverifiedTrackTimeoutSeconds", 240, 0, 3600);
        b.pop();

        b.comment("Анимация появления и исчезновения. Эффекты можно комбинировать.").push("animation");
        ANIM_FADE = b.comment("Плавное изменение прозрачности.").define("fade", true);
        ANIM_SLIDE = b.comment("Выезд со стороны (см. slideDirection).").define("slide", true);
        ANIM_SCALE = b.comment("Увеличение из центра. Красиво сочетается с easingIn = BACK или ELASTIC.").define("scale", false);
        FADE_IN_MS = b.comment("Длительность появления, мс.").defineInRange("fadeInMs", 450, 1, 10000);
        FADE_OUT_MS = b.comment("Длительность исчезновения, мс. Также используется при смене трека.")
                .defineInRange("fadeOutMs", 500, 1, 10000);
        EASING_IN = b.comment("Кривая появления: LINEAR, SINE, QUAD, CUBIC, QUART, EXPO, BACK, ELASTIC, BOUNCE.")
                .defineEnum("easingIn", Easing.CUBIC);
        EASING_OUT = b.comment("Кривая исчезновения.").defineEnum("easingOut", Easing.CUBIC);
        SLIDE_DIRECTION = b.comment("Откуда выезжает: AUTO (от ближайшего края по anchor), LEFT, RIGHT, UP, DOWN.")
                .defineEnum("slideDirection", SlideDirection.AUTO);
        SLIDE_DISTANCE = b.comment("Длина выезда, пикселей интерфейса.").defineInRange("slideDistance", 24, 0, 500);
        b.pop();

        b.comment("Компоновка плашки.").push("layout");
        LINES = b.comment(
                "Строки текста. Плейсхолдеры: {title} (название), {author} (автор), {source} (источник: Музыка/Пластинка).",
                "Всё остальное: обычный текст со стилем [style.plainText]. Часть в [квадратных скобках] выводится,",
                "только если все плейсхолдеры внутри не пустые; строка, где все плейсхолдеры пустые, пропускается.",
                "Символы \\{ \\[ \\] экранируются обратной косой чертой.",
                "Примеры: [\"{title}\", \"{author}\"] или [\"{title}[ - {author}]\"]")
                .defineList("lines", List.of("{title}", "[{author}]"), () -> "{title}", IS_STRING);
        TEXT_ALIGN = b.comment("Выравнивание строк: AUTO (по стороне anchor), LEFT, CENTER, RIGHT.")
                .defineEnum("textAlign", TextAlign.AUTO);
        SHOW_ICON = b.comment("Показывать иконку предмета слева от текста (для пластинок: сама пластинка).")
                .define("showIcon", true);
        MUSIC_ICON = b.comment("Иконка фоновой музыки (id предмета).").define("musicIcon", "minecraft:note_block", IS_STRING);
        RECORD_ICON = b.comment("Иконка пластинки, если не удалось найти сам предмет пластинки.")
                .define("recordIcon", "minecraft:jukebox", IS_STRING);
        CUSTOM_ICON = b.comment("Иконка прочих треков, если мод не задал свою.").define("customIcon", "minecraft:note_block", IS_STRING);
        PADDING = b.comment("Внутренний отступ, px.").defineInRange("padding", 4, 0, 50);
        LINE_SPACING = b.comment("Расстояние между строками, px.").defineInRange("lineSpacing", 2, 0, 50);
        ICON_GAP = b.comment("Расстояние между иконкой и текстом, px.").defineInRange("iconGap", 5, 0, 50);
        MIN_WIDTH = b.comment("Минимальная ширина плашки, px (0: по тексту).").defineInRange("minWidth", 0, 0, 1000);
        BACKGROUND = b.comment("Рисовать фон.").define("background", true);
        BACKGROUND_COLOR = b.comment("Цвет фона #AARRGGBB или #RRGGBB.").define("backgroundColor", "#A0101018", IS_COLOR);
        BORDER_COLOR = b.comment("Цвет рамки #AARRGGBB (прозрачный = без рамки).").define("borderColor", "#60FFFFFF", IS_COLOR);
        b.pop();

        b.comment(
                "Стили частей текста. effects - список эффектов, применяются по порядку: \"id\" или \"id:параметр=значение,...\".",
                "Встроенные эффекты:",
                "  rainbow:speed=0.5,spread=0.06,saturation=0.75,brightness=1 - переливающаяся радуга",
                "  gradient:from=#FF5F6D,to=#FFC371,speed=0 - градиент (speed > 0 - бегущий)",
                "  shake:intensity=1,speed=20 - дрожание",
                "  wave:amplitude=1.5,speed=1,spread=0.5 - волна",
                "  bounce:amplitude=2,speed=1.5,spread=0.4 - подпрыгивание",
                "  pulse:speed=1,min=0.4 - пульсация прозрачности",
                "  blink:speed=2,min=0 - мигание",
                "  glitch:chance=0.04,intensity=2,speed=12 - глитч",
                "  typewriter:speed=25,delay=0 - печатная машинка при появлении",
                "  cascade:delay=0.03,duration=0.3,offset=4 - посимвольное появление",
                "  color:value=#FFFFFF - сменить цвет",
                "Другие моды могут добавлять свои эффекты через API.")
                .push("style");
        defineStyle(b, Element.TITLE, "Название трека.", "#FFFFFF", List.of("rainbow"), true, false);
        defineStyle(b, Element.AUTHOR, "Автор.", "#C8C8D2", List.of("shake:intensity=0.6"), false, false);
        defineStyle(b, Element.SOURCE, "Плейсхолдер {source}.", "#9A9AA8", List.of(), false, true);
        defineStyle(b, Element.TEXT, "Обычный текст в строках.", "#FFD86B", List.of("pulse:speed=0.8,min=0.6"), false, false);
        b.pop();

        b.comment(
                "Настройки для каждого контекста (где находится игрок). В каждом:",
                "  enabled - показывать ли название в этом контексте;",
                "  mode - POPUP (на popupDurationSeconds после начала трека) или ALWAYS (пока играет);",
                "  anchor - угол/край экрана: TOP_LEFT, TOP_CENTER, TOP_RIGHT, CENTER_LEFT, CENTER, CENTER_RIGHT,",
                "             BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT;",
                "  offsetX/offsetY - отступ от края внутрь экрана (для CENTER: сдвиг вправо/вниз);",
                "  scale - масштаб плашки.")
                .push("contexts");
        for (DisplayContext context : DisplayContext.values()) {
            b.comment(context.description).push(context.key());
            CONTEXTS.put(context, new ContextValues(
                    b.define("enabled", context.enabledByDefault),
                    b.defineEnum("mode", context.defaultMode),
                    b.defineEnum("anchor", context.defaultAnchor),
                    b.defineInRange("offsetX", 6, -10000, 10000),
                    b.defineInRange("offsetY", 6, -10000, 10000),
                    b.defineInRange("scale", 1.0, 0.25, 5.0)));
            b.pop();
        }
        b.pop();

        SPEC = b.build();
    }

    private DisplayMusicConfig() {}

    private static void defineStyle(ModConfigSpec.Builder b, Element element, String comment, String color, List<String> effects,
            boolean shadowBold, boolean italic) {
        b.comment(comment).push(element.configKey);
        STYLES.put(element, new StyleValues(
                b.comment("Цвет #RRGGBB (эффекты цвета его переопределяют).").define("color", color, IS_COLOR),
                b.comment("Эффекты.").defineListAllowEmpty("effects", effects, () -> "rainbow", IS_STRING),
                b.define("shadow", true),
                b.define("bold", shadowBold),
                b.define("italic", italic),
                b.define("underlined", false)));
        b.pop();
    }

    private static String contextList() {
        StringBuilder sb = new StringBuilder();
        for (DisplayContext context : DisplayContext.values()) {
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(context.name());
        }
        return sb.toString();
    }

    public static boolean isLoaded() {
        return SPEC.isLoaded();
    }

    public static void onConfigEvent(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC && !(event instanceof ModConfigEvent.Unloading)) {
            ConfigCache.invalidate();
            DisplayMusic.LOGGER.debug("Display Music config reloaded");
        }
    }
}
