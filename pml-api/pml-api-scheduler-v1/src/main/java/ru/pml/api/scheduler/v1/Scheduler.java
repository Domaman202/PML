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
     * Выполняет задачу в глобальном/платформенном игровом потоке и возвращает
     * отменяемый дескриптор. Если задача уже поставлена в очередь, фактическая отмена
     * выполнения может быть невозможна, но дескриптор пометит задачу как отменённую
     * и обёртка не выполнит её.
     *
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи (никогда не {@code null})
     */
    @AnyThread
    default @NotNull ScheduledTask submitGlobal(@NotNull Runnable task) {
        final java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean(false);
        final Runnable r = java.util.Objects.requireNonNull(task, "task");
        runGlobal(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) {
                    r.run();
                }
            }
        });
        return new CancelFlagScheduledTask(cancelled);
    }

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
     * Алиас для {@link #runGlobalLater(long, Runnable)}.
     *
     * @param delayTicks задержка в тиках
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи (никогда не {@code null})
     */
    @AnyThread
    default @NotNull ScheduledTask runLater(long delayTicks, @NotNull Runnable task) {
        return runGlobalLater(delayTicks, task);
    }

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
     * Алиас для {@link #runGlobalRepeating(long, long, Runnable)}.
     *
     * @param initialDelayTicks начальная задержка в тиках
     * @param periodTicks период повторения в тиках
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи (никогда не {@code null})
     */
    @AnyThread
    default @NotNull ScheduledTask runRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    /**
     * Выполняет задачу асинхронно.
     *
     * @param task задача для выполнения (не должна быть {@code null})
     */
    @AnyThread
    void runAsync(@NotNull Runnable task);

    /**
     * Выполняет задачу асинхронно и возвращает отменяемый дескриптор. Если задача уже
     * поставлена в очередь, фактическая отмена выполнения может быть невозможна, но
     * дескриптор пометит задачу как отменённую и обёртка не выполнит её.
     *
     * @param task задача для выполнения (не должна быть {@code null})
     * @return дескриптор задачи (никогда не {@code null})
     */
    @AnyThread
    default @NotNull ScheduledTask submitAsync(@NotNull Runnable task) {
        final java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean(false);
        final Runnable r = java.util.Objects.requireNonNull(task, "task");
        runAsync(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) {
                    r.run();
                }
            }
        });
        return new CancelFlagScheduledTask(cancelled);
    }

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
     * Алиас для {@link #isMainThread()}.
     *
     * @return является ли текущий поток глобальным/основным потоком платформы
     */
    @AnyThread
    default boolean isGlobalThread() {
        return isMainThread();
    }

    /**
     * Возвращает текущее значение счетчика тиков платформы.
     *
     * @return текущий тик (семантика зависит от платформы)
     */
    @AnyThread
    long currentTick();

    /**
     * Выполняет задачу в контексте владельца (игрок/сущность/другой platform-handle),
     * если платформа поддерживает привязку к owner'у. По умолчанию откатывается в
     * {@link #runGlobal(Runnable)}.
     *
     * <p>На Folia это должно выполняться на scheduler'е сущности/региона владельца.</p>
     *
     * @param ownerHandle handle владельца (не должен быть {@code null})
     * @param task задача (не должна быть {@code null})
     */
    @AnyThread
    default void runFor(@NotNull Object ownerHandle, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(ownerHandle, "ownerHandle");
        java.util.Objects.requireNonNull(task, "task");
        runGlobal(task);
    }

    /**
     * Планирует отложенную задачу в контексте владельца. По умолчанию откатывается в
     * {@link #runGlobalLater(long, Runnable)}.
     *
     * @param ownerHandle handle владельца (не должен быть {@code null})
     * @param delayTicks задержка в тиках
     * @param task задача (не должна быть {@code null})
     * @return дескриптор задачи (никогда не {@code null})
     */
    @AnyThread
    default @NotNull ScheduledTask runForLater(@NotNull Object ownerHandle, long delayTicks, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(ownerHandle, "ownerHandle");
        java.util.Objects.requireNonNull(task, "task");
        return runGlobalLater(delayTicks, task);
    }

    /**
     * Планирует повторяющуюся задачу в контексте владельца. По умолчанию откатывается в
     * {@link #runGlobalRepeating(long, long, Runnable)}.
     *
     * @param ownerHandle handle владельца (не должен быть {@code null})
     * @param initialDelayTicks начальная задержка в тиках
     * @param periodTicks период в тиках
     * @param task задача (не должна быть {@code null})
     * @return дескриптор задачи (никогда не {@code null})
     */
    @AnyThread
    default @NotNull ScheduledTask runForRepeating(@NotNull Object ownerHandle, long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(ownerHandle, "ownerHandle");
        java.util.Objects.requireNonNull(task, "task");
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    /**
     * Возвращает {@code true}, если текущий поток владеет контекстом owner'а.
     * По умолчанию откатывается к {@link #isMainThread()}.
     *
     * @param ownerHandle handle владельца (не должен быть {@code null})
     * @return {@code true}, если текущий поток является owning-thread для owner'а
     */
    @AnyThread
    default boolean isOwnedByCurrentThread(@NotNull Object ownerHandle) {
        java.util.Objects.requireNonNull(ownerHandle, "ownerHandle");
        return isMainThread();
    }

    /**
     * Выполняет задачу в region/location контексте (world + block coords).
     * На Folia это должно маршрутизироваться в RegionScheduler.
     * По умолчанию откатывается в {@link #runGlobal(Runnable)}.
     */
    @AnyThread
    default void runAt(@NotNull Object worldHandle, int blockX, int blockZ, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(worldHandle, "worldHandle");
        java.util.Objects.requireNonNull(task, "task");
        runGlobal(task);
    }

    /**
     * Планирует отложенную задачу в region/location контексте.
     * По умолчанию откатывается в {@link #runGlobalLater(long, Runnable)}.
     */
    @AnyThread
    default @NotNull ScheduledTask runAtLater(@NotNull Object worldHandle, int blockX, int blockZ, long delayTicks, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(worldHandle, "worldHandle");
        java.util.Objects.requireNonNull(task, "task");
        return runGlobalLater(delayTicks, task);
    }

    /**
     * Планирует повторяющуюся задачу в region/location контексте.
     * По умолчанию откатывается в {@link #runGlobalRepeating(long, long, Runnable)}.
     */
    @AnyThread
    default @NotNull ScheduledTask runAtRepeating(@NotNull Object worldHandle, int blockX, int blockZ, long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(worldHandle, "worldHandle");
        java.util.Objects.requireNonNull(task, "task");
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    /**
     * Возвращает {@code true}, если текущий поток владеет регионом для указанных координат.
     * По умолчанию откатывается к {@link #isMainThread()}.
     */
    @AnyThread
    default boolean isOwnedByCurrentRegion(@NotNull Object worldHandle, int blockX, int blockZ) {
        java.util.Objects.requireNonNull(worldHandle, "worldHandle");
        return isMainThread();
    }

    /**
     * Простой дескриптор, основанный на флаге отмены (для задач, поставленных в очередь без нативного handle).
     */
    final class CancelFlagScheduledTask implements ScheduledTask {
        private final java.util.concurrent.atomic.AtomicBoolean cancelled;

        CancelFlagScheduledTask(@NotNull java.util.concurrent.atomic.AtomicBoolean cancelled) {
            this.cancelled = java.util.Objects.requireNonNull(cancelled, "cancelled");
        }

        @Override
        public void cancel() {
            cancelled.set(true);
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }

        @Override
        public String toString() {
            return "ScheduledTask{cancelled=" + cancelled.get() + ", mode=cancel-flag}";
        }
    }
}
