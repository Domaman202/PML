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
 * <p>Контракт потоков:
 * <ul>
 *   <li><b>Fabric/однопоточный сервер</b>: {@code global/main} = основной серверный тик-поток.
 *       {@link #isMainThread()} возвращает {@code true} только на этом потоке.</li>
 *   <li><b>Folia</b>: единого main thread нет. {@code global} = поток глобального региона/tick
 *       (global region scheduler). {@link #isMainThread()} на Folia означает "это поток глобального
 *       региона", а не "любой безопасный игровой поток".</li>
 *   <li><b>Region/entity context</b>: для кода, привязанного к миру/локации/сущности, используйте
 *       {@link #runAt(String, double, double, Runnable)} / {@link #runAtEntity(Object, Runnable)} или
 *       {@code WorldService.runAt(...)}.</li>
 * </ul></p>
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
     * Выполняет задачу в контексте мира/координат (region-safe на Folia).
     * По умолчанию fallback в global; адаптеры должны переопределять.
     */
    @AnyThread
    default void runAt(@NotNull String worldName, int blockX, int blockZ, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(worldName, "worldName");
        runGlobal(java.util.Objects.requireNonNull(task, "task"));
    }

    /** Выполняет задачу в контексте сущности (entity scheduler на Folia). */
    @AnyThread
    default void runAtEntity(@NotNull Object entityHandle, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(entityHandle, "entityHandle");
        runFor(entityHandle, java.util.Objects.requireNonNull(task, "task"));
    }

    /** Контекст выполнения (переносимый). */
    @Stable
    final class TaskContext {
        private final String world;
        private final Integer x;
        private final Integer z;
        private final Object entity;

        private TaskContext(String world, Integer x, Integer z, Object entity) {
            this.world = world; this.x = x; this.z = z; this.entity = entity;
        }
        public static @NotNull TaskContext global() { return new TaskContext(null, null, null, null); }
        public static @NotNull TaskContext world(@NotNull String world, int x, int z) { return new TaskContext(world, Integer.valueOf(x), Integer.valueOf(z), null); }
        public static @NotNull TaskContext entity(@NotNull Object entity) { return new TaskContext(null, null, null, entity); }
        public String world() { return world; }
        public Integer x() { return x; }
        public Integer z() { return z; }
        public Object entity() { return entity; }
        public boolean isGlobal() { return world == null && entity == null; }
    }

    /** Выполняет задачу в указанном контексте. */
    @AnyThread
    default void runIn(@NotNull TaskContext context, @NotNull Runnable task) {
        java.util.Objects.requireNonNull(context, "context");
        java.util.Objects.requireNonNull(task, "task");
        if (context.entity() != null) { runAtEntity(context.entity(), task); return; }
        if (context.world() != null && context.x() != null && context.z() != null) { runAt(context.world(), context.x().intValue(), context.z().intValue(), task); return; }
        runGlobal(task);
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
