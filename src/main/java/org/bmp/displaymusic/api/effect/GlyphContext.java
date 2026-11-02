package org.bmp.displaymusic.api.effect;

/**
 * Изменяемое состояние одного символа во время отрисовки. Эффекты читают входные поля и меняют выходные.
 */
public final class GlyphContext {
    // Вход
    /** Индекс символа внутри его элемента (название, автор и т.д.). */
    public int index;
    /** Количество символов в элементе. */
    public int count;
    /** Индекс символа по всему оверлею, полезен для эффектов, которые охватывают все строки. */
    public int globalIndex;
    /** Количество символов во всём оверлее. */
    public int globalCount;
    public int lineIndex;
    public int codepoint;
    /** Секунды от произвольного момента, для зацикленных эффектов. */
    public float time;
    /** Секунды с момента появления текущего трека на экране, для одноразовых эффектов вроде печатной машинки. */
    public float shownTime;
    /** Прогресс анимации появления/исчезновения после easing, {@code 0..1}. */
    public float animation;
    /** Ширина символа (шаг по горизонтали) в пикселях. */
    public float width;
    public float height;

    // Выход
    public float offsetX;
    public float offsetY;
    public float scale;
    /** Умножается на прозрачность оверлея. */
    public float alpha;
    /** Цвет текста, {@code 0xRRGGBB}. */
    public int rgb;
    public boolean visible;

    public void reset(int baseRgb) {
        offsetX = 0;
        offsetY = 0;
        scale = 1;
        alpha = 1;
        rgb = baseRgb;
        visible = true;
    }
}
