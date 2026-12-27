package ru.pml.api.base;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Метод или его колбэк выполняется на фоновом потоке.
 *
 * <p>Внутри нельзя трогать мир, реестры и сущности — только вычисления и I/O.
 * Результат возвращается в игровой поток через {@code Scheduler.runGlobal}.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface WorkerThread {
}
