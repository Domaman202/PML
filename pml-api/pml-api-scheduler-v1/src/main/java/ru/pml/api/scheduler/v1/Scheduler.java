package ru.pml.api.scheduler.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Portable task scheduler.
 *
 * <p>Provides global (game/main/global-region) and async scheduling. Region/entity-bound
 * scheduling is platform-specific and may be exposed by platform adapters as additional
 * services until a portable world/entity context API exists.</p>
 *
 * <p>Thread semantics are platform-dependent: on single-thread platforms {@link #isMainThread()}
 * means the main game thread; on Folia it means the global tick thread (there is no single
 * main thread). Prefer explicit context-specific platform bridges for region-bound work.</p>
 */
@Stable
public interface Scheduler {

    /**
     * Gets the required scheduler service.
     *
     * @param ctx platform context (must not be {@code null})
     * @return scheduler service (never {@code null})
     */
    static @NotNull Scheduler of(@NotNull PlatformContext ctx) {
        return ctx.service(Scheduler.class);
    }

    /**
     * Gets the optional scheduler service.
     *
     * @param ctx platform context (must not be {@code null})
     * @return scheduler service, if registered
     */
    static @NotNull Optional<Scheduler> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(Scheduler.class);
    }

    /**
     * Runs a task on the global/platform game thread.
     *
     * @param task task to run (must not be {@code null})
     */
    @AnyThread
    void runGlobal(@NotNull Runnable task);

    /**
     * Schedules a delayed task on the global/platform game thread.
     *
     * @param delayTicks delay in ticks
     * @param task task to run (must not be {@code null})
     * @return cancellable task handle (never {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runGlobalLater(long delayTicks, @NotNull Runnable task);

    /**
     * Schedules a repeating task on the global/platform game thread.
     *
     * @param initialDelayTicks initial delay in ticks
     * @param periodTicks repeat period in ticks
     * @param task task to run (must not be {@code null})
     * @return cancellable task handle (never {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runGlobalRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task);

    /**
     * Runs a task asynchronously.
     *
     * @param task task to run (must not be {@code null})
     */
    @AnyThread
    void runAsync(@NotNull Runnable task);

    /**
     * Schedules a delayed async task.
     *
     * @param delayMillis delay in milliseconds
     * @param task task to run (must not be {@code null})
     * @return cancellable task handle (never {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runAsyncLater(long delayMillis, @NotNull Runnable task);

    /**
     * Schedules a repeating async task.
     *
     * @param initialDelayMillis initial delay in milliseconds
     * @param periodMillis repeat period in milliseconds
     * @param task task to run (must not be {@code null})
     * @return cancellable task handle (never {@code null})
     */
    @AnyThread
    @NotNull ScheduledTask runAsyncRepeating(long initialDelayMillis, long periodMillis, @NotNull Runnable task);

    /**
     * Returns {@code true} when called on the platform "main" thread.
     *
     * <p>On Folia there is no single main thread; implementations should return {@code true}
     * for the global tick thread.</p>
     *
     * @return whether current thread is the platform main/global thread
     */
    @AnyThread
    boolean isMainThread();

    /**
     * Returns the current platform tick counter.
     *
     * @return current tick (semantics depend on platform)
     */
    @AnyThread
    long currentTick();
}
