package ru.pml.api.base;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Метод обязан вызываться на игровом потоке: на Fabric/Bukkit/Paper — main,
 * на Folia — поток владеющего региона или сущности.
 *
 * <p>Аннотация описывает контракт вызова, а не реализацию. Из другого потока
 * задачу нужно перевести через {@code Scheduler.runGlobal/runAt/runFor}.</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface GameThread {
}
