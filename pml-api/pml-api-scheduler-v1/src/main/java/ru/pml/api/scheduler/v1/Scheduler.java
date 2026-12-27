package ru.pml.api.scheduler.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Портируемый планировщик задач.
 *
 * <p>Предоставляет глобальное (игровой/основной/global-region) и асинхронное планирование.
 * Планирование, привязанное к региону или сущности, зависит от платформы и может предоставляться
 * адаптерами платформы как дополнительные сервисы, пока не появится портируемый API контекста
 * мира/сущности.</p>
 *
 * <p>Семантика потоков зависит от платформы: на однопоточных платформах {@link #isMainThread()}
 * означает основной игровой поток; на Folia это означает поток глобального тика (единого
 * основного потока нет). Для работы, привязанной к региону, предпочитайте явные платформенные
 * мосты с учетом контекста.</p>
 */
@Stable
public interface Scheduler {

    /**
     * Возвращает обязательный сервис планировщика.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис планировщика (никогда не {@code null})
     */
    static @NotNull Scheduler of(@NotNull PlatformContext ctx) {
        return ctx.service(Scheduler.class);
    }

    /**
     * Возвращает необязательный сервис планировщика.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис планировщика, если он зарегистрирован
     */
    static @NotNull Optional<Scheduler> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(Scheduler.class);
    }

    /**
     * Выполняет задачу в глобальном/платформенном игровом потоке.
     *
     * @param task задача для выполнения (не должна быть {@code null})
     */
    @AnyThread
    void runGlobal(@NotNull Runnable task);

    /**
     * Планирует отложенную задачу в глобальном/платформенном игровом потоке.
     *
     * @param delayTicks задержка в тиках
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи с возможностью отмены (никогда не {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runGlobalLater(long delayTicks, @NotNull Runnable task);

    /**
     * Планирует повторяющуюся задачу в глобальном/платформенном игровом потоке.
     *
     * @param initialDelayTicks начальная задержка в тиках
     * @param periodTicks период повторения в тиках
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи с возможностью отмены (никогда не {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runGlobalRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task);

    /**
     * Выполняет задачу асинхронно.
     *
     * @param task задача для выполнения (не должна быть {@code null})
     */
    @AnyThread
    void runAsync(@NotNull Runnable task);

    /**
     * Планирует отложенную асинхронную задачу.
     *
     * @param delayMillis задержка в миллисекундах
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи с возможностью отмены (никогда не {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runAsyncLater(long delayMillis, @NotNull Runnable task);

    /**
     * Планирует повторяющуюся асинхронную задачу.
     *
     * @param initialDelayMillis начальная задержка в миллисекундах
     * @param periodMillis период повторения в миллисекундах
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи с возможностью отмены (никогда не {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runAsyncRepeating(long initialDelayMillis, long periodMillis, @NotNull Runnable task);

    /**
     * Возвращает {@code true}, если вызов выполнен в «основном» потоке платформы.
     *
     * <p>На Folia единого основного потока нет; реализации должны возвращать {@code true}
     * для потока глобального тика.</p>
     *
     * @return является ли текущий поток основным/глобальным потоком платформы
     */
    @AnyThread
    boolean isMainThread();

    /**
     * Возвращает текущее значение счетчика тиков платформы.
     *
     * @return текущий тик (семантика зависит от платформы)
     */
    @AnyThread
    long currentTick();
}
