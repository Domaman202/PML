package ru.pml.api.base;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Метод можно вызывать из любого потока.
 *
 * <p>Для реализаций в {@code core} это значит, что состояние либо неизменно,
 * либо защищено concurrent-примитивами. Адаптер, подменяющий сервис, обязан
 * сохранить это свойство.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface AnyThread {
}
