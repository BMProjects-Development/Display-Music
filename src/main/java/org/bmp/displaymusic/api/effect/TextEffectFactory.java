package org.bmp.displaymusic.api.effect;

/**
 * Создаёт эффект из параметров, записанных в конфиге, например {@code "shake:intensity=2,speed=30"}.
 * Вызывается заново при каждой перезагрузке конфига.
 */
@FunctionalInterface
public interface TextEffectFactory {
    TextEffect create(EffectParams params);
}
