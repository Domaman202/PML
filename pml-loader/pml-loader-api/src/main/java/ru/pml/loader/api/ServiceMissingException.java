package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Бросается, когда адаптер забыл зарегистрировать нужный сервис. */
public final class ServiceMissingException extends RuntimeException {

    /**
     * Создаёт исключение для незарегистрированного сервиса.
     *
     * @param type тип сервиса (не {@code null})
     */
    public ServiceMissingException(@NotNull Class<?> type) {
        super("PML service not registered: " + type.getName()
                + ". Check adapter wiring (ContextBuilder#service).");
    }

    /**
     * Создаёт исключение для незарегистрированного сервиса с причиной.
     *
     * @param type тип сервиса (не {@code null})
     * @param cause причина (может быть {@code null})
     */
    public ServiceMissingException(@NotNull Class<?> type, @Nullable Throwable cause) {
        super("PML service not registered: " + type.getName()
                + ". Check adapter wiring (ContextBuilder#service).", cause);
    }
}
