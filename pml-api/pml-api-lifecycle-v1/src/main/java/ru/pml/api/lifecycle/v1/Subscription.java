package ru.pml.api.lifecycle.v1;

import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

/**
 * Handle подписки на событие, позволяющий отменить регистрацию слушателя.
 */
@Stable
@FunctionalInterface
public interface Subscription extends AutoCloseable {

    /**
     * Отменяет подписку (идемпотентно, если реализация поддерживает это).
     */
    @AnyThread
    void unsubscribe();

    /**
     * Алиас для {@link #unsubscribe()}.
     */
    @Override
    @AnyThread
    default void close() {
        unsubscribe();
    }
}
