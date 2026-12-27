package ru.pml.api.scheduler.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/**
 * Handle for a scheduled task.
 */
@Stable
public interface ScheduledTask {

    /**
     * No-op task handle (nothing was scheduled / already inactive).
     *
     * @return shared no-op task handle (never {@code null})
     */
    static @NotNull ScheduledTask noop() {
        return NoopScheduledTask.INSTANCE;
    }

    /**
     * Cancels the task. Safe to call multiple times.
     */
    void cancel();

    /**
     * @return {@code true} if the task is cancelled or no longer active
     */
    boolean isCancelled();
}
