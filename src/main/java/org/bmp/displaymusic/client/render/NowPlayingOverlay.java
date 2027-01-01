package org.bmp.displaymusic.client.render;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import org.bmp.displaymusic.DisplayMusic;
import org.bmp.displaymusic.api.TrackInfo;
import org.bmp.displaymusic.api.effect.GlyphContext;
import org.bmp.displaymusic.api.effect.TextEffect;
import org.bmp.displaymusic.client.ContextResolver;
import org.bmp.displaymusic.client.DisplayContext;
import org.bmp.displaymusic.config.ConfigCache;
import org.bmp.displaymusic.config.ConfigCache.ElementStyle;
import org.bmp.displaymusic.config.ConfigEnums.Anchor;
import org.bmp.displaymusic.config.ConfigEnums.DisplayMode;
import org.bmp.displaymusic.config.ConfigEnums.SlideDirection;
import org.bmp.displaymusic.config.ConfigEnums.TextAlign;
import org.bmp.displaymusic.config.DisplayMusicConfig;
import org.bmp.displaymusic.config.LayoutTemplate.Segment;
import org.bmp.displaymusic.core.ActiveTrack;
import org.bmp.displaymusic.core.MusicTracker;

/**
 * Панель "Сейчас играет": состояние анимации обновляется раз в кадр в {@link #update()}, а рисуется она
 * либо в HUD-слое (когда экран не открыт), либо после отрисовки текущего экрана.
 */
public final class NowPlayingOverlay {
    public static final NowPlayingOverlay INSTANCE = new NowPlayingOverlay();
    public static final ResourceLocation LAYER_ID = ResourceLocation.fromNamespaceAndPath(DisplayMusic.MODID, "now_playing");
    private static final int ICON_SIZE = 16;

    private record Glyph(FormattedCharSequence text, int codepoint, float width, ElementStyle style, int index, int count) {}

    @Nullable
    private ActiveTrack displayed;
    private final PopupTimer timer = new PopupTimer();
    private long lastFrame = -1;
    @Nullable
    private DisplayContext context;
    @Nullable
    private DisplayContext lastContext;
    private boolean contextVisible;
    private final GlyphContext glyph = new GlyphContext();

    private NowPlayingOverlay() {}

    public void registerLayer(RegisterGuiLayersEvent event) {
        event.registerAboveAll(LAYER_ID, (graphics, deltaTracker) -> {
            if (Minecraft.getInstance().screen == null) {
                render(graphics);
            }
        });
    }

    public void onScreenRender(ScreenEvent.Render.Post event) {
        GuiGraphics graphics = event.getGuiGraphics();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500);
        render(graphics);
        graphics.pose().popPose();
    }

    public void update() {
        long now = Util.getMillis();
        float delta = lastFrame < 0 ? 0 : Mth.clamp(now - lastFrame, 0, 250);
        lastFrame = now;
        if (!DisplayMusicConfig.isLoaded()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        context = ContextResolver.resolve(mc);
        contextVisible = isContextVisible(mc, context);
        ActiveTrack selected = DisplayMusicConfig.ENABLED.get() ? MusicTracker.INSTANCE.current() : null;

        if (context != lastContext) {
            lastContext = context;
            if (contextVisible && displayed != null && DisplayMusicConfig.REPLAY_ON_CONTEXT_CHANGE.get()
                    && mode() == DisplayMode.POPUP) {
                timer.restart(now);
            }
        }

        // Другой трек ждёт, пока старый не исчезнет полностью.
        if (displayed != selected && timer.progress <= 0) {
            displayed = selected;
            timer.restart(now);
        }
        timer.update(now, delta, displayed != null && displayed == selected && contextVisible,
                mode() == DisplayMode.ALWAYS, popupMillis(), DisplayMusicConfig.FADE_IN_MS.get(), DisplayMusicConfig.FADE_OUT_MS.get());
    }

    public boolean canShow(ActiveTrack selected) {
        Minecraft mc = Minecraft.getInstance();
        DisplayContext next = ContextResolver.resolve(mc);
        if (!DisplayMusicConfig.ENABLED.get() || !isContextVisible(mc, next)) {
            return false;
        }
        return selected != displayed || DisplayMusicConfig.CONTEXTS.get(next).mode().get() == DisplayMode.ALWAYS
                || (next != lastContext && DisplayMusicConfig.REPLAY_ON_CONTEXT_CHANGE.get())
                || !timer.expired(Util.getMillis(), popupMillis());
    }

    private static boolean isContextVisible(Minecraft mc, @Nullable DisplayContext context) {
        if (context == null || !DisplayMusicConfig.CONTEXTS.get(context).enabled().get()) {
            return false;
        }
        if (context.inWorld && mc.level != null) {
            if (DisplayMusicConfig.HIDE_WHEN_HUD_HIDDEN.get() && mc.options.hideGui) {
                return false;
            }
            return !DisplayMusicConfig.HIDE_WHEN_DEBUG_SCREEN.get() || !mc.getDebugOverlay().showDebugScreen();
        }
        return true;
    }

    private DisplayMode mode() {
        return context != null ? DisplayMusicConfig.CONTEXTS.get(context).mode().get() : DisplayMode.POPUP;
    }

    private static long popupMillis() {
        return (long) (DisplayMusicConfig.POPUP_DURATION.get() * 1000);
    }

    private void render(GuiGraphics graphics) {
        ActiveTrack track = displayed;
        if (track == null || timer.progress <= 0 || !contextVisible || context == null || !DisplayMusicConfig.isLoaded()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        ConfigCache cache = ConfigCache.get();
        DisplayMusicConfig.ContextValues settings = DisplayMusicConfig.CONTEXTS.get(context);
        TrackInfo info = track.info();

        List<List<Glyph>> lines = layout(font, cache, info);
        if (lines.isEmpty()) {
            return;
        }
        float[] lineWidths = new float[lines.size()];
        float contentWidth = 0;
        int glyphCount = 0;
        for (int i = 0; i < lines.size(); i++) {
            for (Glyph g : lines.get(i)) {
                lineWidths[i] += g.width();
            }
            contentWidth = Math.max(contentWidth, lineWidths[i]);
            glyphCount += lines.get(i).size();
        }
        int lineHeight = font.lineHeight;
        int spacing = DisplayMusicConfig.LINE_SPACING.get();
        int textHeight = lines.size() * lineHeight + (lines.size() - 1) * spacing;

        ItemStack icon = info.icon().isEmpty() ? cache.icons.get(info.source()) : info.icon();
        boolean showIcon = DisplayMusicConfig.SHOW_ICON.get() && icon != null && !icon.isEmpty();
        int iconSpace = showIcon ? ICON_SIZE + DisplayMusicConfig.ICON_GAP.get() : 0;
        int padding = DisplayMusicConfig.PADDING.get();
        int innerHeight = Math.max(showIcon ? ICON_SIZE : 0, textHeight);
        float boxWidth = Math.max(DisplayMusicConfig.MIN_WIDTH.get(), iconSpace + contentWidth + padding * 2);
        float boxHeight = innerHeight + padding * 2;

        Anchor anchor = settings.anchor().get();
        float scale = settings.scale().get().floatValue();
        float x = position(anchor.horizontal, graphics.guiWidth(), boxWidth * scale, settings.offsetX().get());
        float y = position(anchor.vertical, graphics.guiHeight(), boxHeight * scale, settings.offsetY().get());

        float eased = (timer.appearing ? DisplayMusicConfig.EASING_IN : DisplayMusicConfig.EASING_OUT).get().apply((float) timer.progress);
        float alpha = DisplayMusicConfig.ANIM_FADE.get() ? Mth.clamp(eased, 0, 1) : 1;
        float animScale = DisplayMusicConfig.ANIM_SCALE.get() ? Math.max(0, 0.5f + 0.5f * eased) : 1;
        if (DisplayMusicConfig.ANIM_SLIDE.get()) {
            float distance = (1 - eased) * DisplayMusicConfig.SLIDE_DISTANCE.get();
            switch (slideDirection(anchor)) {
                case LEFT -> x -= distance;
                case RIGHT -> x += distance;
                case UP -> y -= distance;
                case DOWN -> y += distance;
                default -> {}
            }
        }
        if (alpha <= 0.01f) {
            return;
        }

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + boxWidth * scale / 2, y + boxHeight * scale / 2, 0);
        pose.scale(scale * animScale, scale * animScale, 1);
        pose.translate(-boxWidth / 2, -boxHeight / 2, 0);

        if (DisplayMusicConfig.BACKGROUND.get()) {
            int w = Mth.ceil(boxWidth);
            int h = Mth.ceil(boxHeight);
            graphics.fill(0, 0, w, h, multiplyAlpha(cache.backgroundColor, alpha));
            if ((cache.borderColor >>> 24) > 0) {
                graphics.renderOutline(0, 0, w, h, multiplyAlpha(cache.borderColor, alpha));
            }
        }
        if (showIcon && alpha > 0.35f) {
            graphics.renderItem(icon, padding, padding + (innerHeight - ICON_SIZE) / 2);
        }

        TextAlign align = DisplayMusicConfig.TEXT_ALIGN.get();
        int alignment = align == TextAlign.AUTO ? anchor.horizontal : align == TextAlign.LEFT ? -1 : align == TextAlign.CENTER ? 0 : 1;
        float textX = padding + iconSpace;
        float textY = padding + (innerHeight - textHeight) / 2f;
        long now = Util.getMillis();
        glyph.time = (now % 3_600_000L) / 1000f;
        glyph.shownTime = (now - timer.shownAt) / 1000f;
        glyph.animation = eased;
        glyph.globalCount = glyphCount;
        glyph.height = lineHeight;
        int globalIndex = 0;
        for (int i = 0; i < lines.size(); i++) {
            float cx = textX + (alignment < 0 ? 0 : alignment == 0 ? (contentWidth - lineWidths[i]) / 2 : contentWidth - lineWidths[i]);
            float cy = textY + i * (lineHeight + spacing);
            for (Glyph g : lines.get(i)) {
                drawGlyph(graphics, font, g, cx, cy, alpha, i, globalIndex++);
                cx += g.width();
            }
        }
        pose.popPose();
    }

    private void drawGlyph(GuiGraphics graphics, Font font, Glyph g, float x, float y, float alpha, int line, int globalIndex) {
        glyph.index = g.index();
        glyph.count = g.count();
        glyph.globalIndex = globalIndex;
        glyph.lineIndex = line;
        glyph.codepoint = g.codepoint();
        glyph.width = g.width();
        glyph.reset(g.style().rgb());
        for (TextEffect effect : g.style().effects()) {
            effect.apply(glyph);
        }
        int a = (int) (Mth.clamp(alpha * glyph.alpha, 0, 1) * 255);
        if (!glyph.visible || a < 5 || Character.isWhitespace(g.codepoint())) {
            return;
        }
        int color = a << 24 | glyph.rgb & 0xFFFFFF;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + glyph.offsetX, y + glyph.offsetY, 0);
        if (glyph.scale != 1) {
            pose.translate(g.width() / 2, glyph.height / 2, 0);
            pose.scale(glyph.scale, glyph.scale, 1);
            pose.translate(-g.width() / 2, -glyph.height / 2, 0);
        }
        graphics.drawString(font, g.text(), 0f, 0f, color, g.style().shadow());
        pose.popPose();
    }

    private static List<List<Glyph>> layout(Font font, ConfigCache cache, TrackInfo info) {
        List<List<Segment>> lines = cache.template.expand(element -> switch (element) {
            case TITLE -> info.title().getString();
            case AUTHOR -> info.author().getString();
            case SOURCE -> I18n.get(info.source().translationKey());
            case TEXT -> "";
        });
        List<List<Glyph>> result = new ArrayList<>(lines.size());
        for (List<Segment> line : lines) {
            List<Glyph> glyphs = new ArrayList<>();
            for (Segment segment : line) {
                ElementStyle style = cache.styles.get(segment.element());
                int[] codepoints = segment.text().codePoints().toArray();
                for (int i = 0; i < codepoints.length; i++) {
                    FormattedCharSequence text = FormattedCharSequence.forward(Character.toString(codepoints[i]), style.style());
                    glyphs.add(new Glyph(text, codepoints[i], font.width(text), style, i, codepoints.length));
                }
            }
            result.add(glyphs);
        }
        return result;
    }

    private static float position(int side, int screenSize, float boxSize, int offset) {
        return switch (side) {
            case -1 -> offset;
            case 0 -> (screenSize - boxSize) / 2 + offset;
            default -> screenSize - boxSize - offset;
        };
    }

    private static SlideDirection slideDirection(Anchor anchor) {
        SlideDirection direction = DisplayMusicConfig.SLIDE_DIRECTION.get();
        if (direction != SlideDirection.AUTO) {
            return direction;
        }
        if (anchor.horizontal != 0) {
            return anchor.horizontal < 0 ? SlideDirection.LEFT : SlideDirection.RIGHT;
        }
        return anchor.vertical > 0 ? SlideDirection.DOWN : SlideDirection.UP;
    }

    private static int multiplyAlpha(int argb, float alpha) {
        int a = (int) ((argb >>> 24) * alpha);
        return a << 24 | argb & 0xFFFFFF;
    }
}
