package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/** Шина событий. Доставка прерывается, только если событие — {@link CancellableEvent} и отменено. */
@Stable
public interface EventBus {

    static @NotNull EventBus of(@NotNull PlatformContext ctx) {
        return ctx.service(EventBus.class);
    }

    /** Сервиса может не быть на этой платформе. */
    static @NotNull Optional<EventBus> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(EventBus.class);
    }

    /** Регистрирует слушателя для точного типа события. Аргументы не должны быть null. */
    <T extends Event> void listen(@NotNull Class<T> type, @NotNull EventPriority priority, @NotNull Listener<T> listener);

    default <T extends Event> void listen(@NotNull Class<T> type, @NotNull Listener<T> listener) {
        listen(type, EventPriority.NORMAL, listener);
    }

    /**
     * Регистрирует слушателя и возвращает handle для отписки.
     *
     * <p>Реализация по умолчанию делегирует в {@link #listen(Class, EventPriority, Listener)}
     * и использует {@link #unlisten(Class, Listener)} при отписке.</p>
     */
    @AnyThread
    default <T extends Event> @NotNull Subscription subscribe(@NotNull Class<T> type, @NotNull EventPriority priority, @NotNull Listener<T> listener) {
        listen(type, priority, listener);
        return new Subscription() {
            @Override
            public void unsubscribe() {
                unlisten(type, listener);
            }
        };
    }

    /**
     * Регистрирует слушателя с приоритетом {@link EventPriority#NORMAL} и возвращает handle для отписки.
     */
    @AnyThread
    default <T extends Event> @NotNull Subscription subscribe(@NotNull Class<T> type, @NotNull Listener<T> listener) {
        return subscribe(type, EventPriority.NORMAL, listener);
    }

    /**
     * Регистрирует слушателя с владельцем (для групповой отписки при reload/shutdown).
     */
    @AnyThread
    default <T extends Event> @NotNull Subscription subscribe(@NotNull Object owner,
                                                              @NotNull Class<T> type,
                                                              @NotNull EventPriority priority,
                                                              @NotNull Listener<T> listener) {
        return subscribe(type, priority, listener);
    }

    /**
     * Регистрирует слушателя с владельцем и приоритетом {@link EventPriority#NORMAL}.
     */
    @AnyThread
    default <T extends Event> @NotNull Subscription subscribe(@NotNull Object owner,
                                                              @NotNull Class<T> type,
                                                              @NotNull Listener<T> listener) {
        return subscribe(owner, type, EventPriority.NORMAL, listener);
    }

    /** Отписывает все слушатели указанного владельца. */
    @AnyThread
    default void unsubscribeAll(@NotNull Object owner) {
        // optional
    }

    /** Удаляет ранее зарегистрированного слушателя для точного типа события. Аргументы null игнорируются. */
    <T extends Event> void unlisten(@NotNull Class<T> type, @NotNull Listener<T> listener);

    /** Снимает всех слушателей. Используется при полной перезагрузке модов. */
    @AnyThread
    void clear();

    /**
     * Доставить событие всем слушателям и вернуть его (возможно, отменённое).
     * Доставка идёт по точному классу события ({@code event.getClass()}).
     * Слушатели выполняются в потоке вызова; на Folia адаптер обязан вызывать
     * {@code post} в нужном region/global потоке — потокобезопасность шины не
     * означает потокобезопасность состояния самих слушателей.
     * Null event не допускается.
     */
    @AnyThread
    <T extends Event> @NotNull T post(@NotNull T event);

    @FunctionalInterface
    interface Listener<T extends Event> {
        void on(@NotNull T event);
    }
}
