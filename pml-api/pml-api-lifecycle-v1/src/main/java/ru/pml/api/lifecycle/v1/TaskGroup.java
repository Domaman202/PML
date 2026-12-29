package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

/**
 * Группа задач/ресурсов с общим жизненным циклом.
 *
 * <p>Удобно для привязки listeners/tasks/handles к reload/shutdown мода.
 * Все зарегистрированные ресурсы закрываются/отписываются при {@link #close()}.</p>
 */
@Stable
public interface TaskGroup extends AutoCloseable {

    /**
     * Регистрирует listener в EventBus и автоматически отписывает его при close().
     */
    @AnyThread
    <T extends Event> @NotNull Subscription listen(@NotNull EventBus bus,
                                                   @NotNull Class<T> type,
                                                   @NotNull EventPriority priority,
                                                   @NotNull EventBus.Listener<T> listener);

    @AnyThread
    default <T extends Event> @NotNull Subscription listen(@NotNull EventBus bus,
                                                           @NotNull Class<T> type,
                                                           @NotNull EventBus.Listener<T> listener) {
        return listen(bus, type, EventPriority.NORMAL, listener);
    }

    /**
     * Добавляет произвольный ресурс для закрытия при close().
     */
    @AnyThread
    @NotNull <T extends AutoCloseable> T track(@NotNull T closeable);

    /**
     * Добавляет hook, который будет выполнен при close().
     */
    @AnyThread
    void onClose(@NotNull Runnable hook);

    /**
     * @return true, если группа уже закрыта.
     */
    boolean isClosed();

    /**
     * Закрывает все tracked ресурсы/listeners/hooks (идемпотентно).
     */
    @Override
    @AnyThread
    void close();

    /**
     * Создаёт новую пустую группу задач/ресурсов.
     */
    static @NotNull TaskGroup create() {
        return new SimpleTaskGroup();
    }
}
