package org.bmp.displaymusic.api.effect;

/**
 * Посимвольный текстовый эффект. Эффекты одного элемента применяются в том порядке, в котором перечислены в конфиге,
 * поэтому {@code ["rainbow", "pulse"]} сначала красит символ, а затем меняет его прозрачность.
 */
@FunctionalInterface
public interface TextEffect {
    void apply(GlyphContext glyph);
}
