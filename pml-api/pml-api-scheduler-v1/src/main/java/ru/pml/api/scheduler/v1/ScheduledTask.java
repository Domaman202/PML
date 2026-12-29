package ru.pml.api.scheduler.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/**
 * Дескриптор запланированной задачи.
 */
@Stable
public interface ScheduledTask extends AutoCloseable {

    /**
     * Дескриптор задачи-заглушки (ничего не было запланировано / уже неактивна).
     *
     * @return общий дескриптор задачи-заглушки (никогда не {@code null})
     */
    static @NotNull ScheduledTask noop() {
        return NoopScheduledTask.INSTANCE;
    }

    /**
     * Отменяет задачу. Безопасно вызывать несколько раз.
     */
    void cancel();

    /**
     * @return {@code true}, если задача отменена или больше не активна
     */
    boolean isCancelled();

    /**
     * @return {@code true}, если задача еще активна (не отменена)
     */
    default boolean isActive() {
        return !isCancelled();
    }

    /** Alias for {@link #cancel()} for try-with-resources / scope tracking. */
    @Override
    default void close() {
        cancel();
    }
}
