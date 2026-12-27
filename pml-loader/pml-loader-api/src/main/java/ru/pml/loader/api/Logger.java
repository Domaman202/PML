package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

import java.util.Optional;

/** Минимальный логгер загрузчика, не зависящий от платформы. */
@Stable
@AnyThread
public interface Logger {

    /**
     * Логирует debug-сообщение.
     *
     * @param message сообщение (не {@code null})
     */
    void debug(@NotNull String message);

    /**
     * Логирует info-сообщение.
     *
     * @param message сообщение (не {@code null})
     */
    void info(@NotNull String message);

    /**
     * Логирует warning-сообщение.
     *
     * @param message сообщение (не {@code null})
     */
    void warn(@NotNull String message);

    /**
     * Логирует error-сообщение.
     *
     * @param message сообщение (не {@code null})
     * @param cause причина (может быть {@code null})
     */
    void error(@NotNull String message, @Nullable Throwable cause);

    /** Типизированный доступ к обязательному сервису, как у остальных API. */
    static @NotNull Logger of(@NotNull PlatformContext ctx) {
        return ctx.service(Logger.class);
    }

    /** Сервиса может не быть на этой платформе. */
    static @NotNull Optional<Logger> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(Logger.class);
    }
}
