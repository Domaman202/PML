package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

import java.util.Optional;

/**
 * Совместимый loader-алиас для {@link ru.pml.api.logging.v1.Logger}.
 *
 * <p>Новые модули могут использовать {@code ru.pml.api.logging.v1.Logger} напрямую.</p>
 */
@Stable
@AnyThread
public interface Logger extends ru.pml.api.logging.v1.Logger {

    /** Возвращает именованный логгер с тем же backend'ом. */
    @Override
    default @NotNull Logger named(@NotNull String name) {
        final Logger self = this;
        final String n = (name == null || name.trim().isEmpty()) ? self.name() : name.trim();
        return new Logger() {
            @Override public void debug(@NotNull String message) { self.debug("[" + n + "] " + message); }
            @Override public void info(@NotNull String message) { self.info("[" + n + "] " + message); }
            @Override public void warn(@NotNull String message) { self.warn("[" + n + "] " + message); }
            @Override public void error(@NotNull String message, @org.jetbrains.annotations.Nullable Throwable cause) { self.error("[" + n + "] " + message, cause); }
            @Override public void debug(@NotNull String message, @org.jetbrains.annotations.Nullable Throwable cause) { self.debug("[" + n + "] " + message, cause); }
            @Override public void warn(@NotNull String message, @org.jetbrains.annotations.Nullable Throwable cause) { self.warn("[" + n + "] " + message, cause); }
            @Override public @NotNull String name() { return n; }
        };
    }

    /** Типизированный доступ к обязательному сервису, как у остальных API. */
    static @NotNull Logger of(@NotNull PlatformContext ctx) {
        return ctx.service(Logger.class);
    }

    /** Сервиса может не быть на этой платформе. */
    static @NotNull Optional<Logger> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(Logger.class);
    }

    /** Получает логгер из контекста или возвращает fallback в stdout/stderr. */
    static @NotNull Logger of(@NotNull PlatformContext ctx, @NotNull String name) {
        Logger base = ctx.optionalService(Logger.class).orElseGet(Logger::stdout);
        return base.named(name);
    }

    /** Простой fallback-логгер в stdout/stderr. */
    static @NotNull Logger stdout() {
        final ru.pml.api.logging.v1.Logger base = ru.pml.api.logging.v1.Logger.stdout();
        return new Logger() {
            @Override public void debug(@NotNull String message) { base.debug(message); }
            @Override public void info(@NotNull String message) { base.info(message); }
            @Override public void warn(@NotNull String message) { base.warn(message); }
            @Override public void error(@NotNull String message, @org.jetbrains.annotations.Nullable Throwable cause) { base.error(message, cause); }
            @Override public @NotNull String name() { return base.name(); }
        };
    }

    /** Создаёт stdout-логгер с именем компонента. */
    static @NotNull Logger get(@NotNull String name) {
        return stdout(name);
    }

    /** Простой fallback-логгер в stdout/stderr с именем компонента. */
    static @NotNull Logger stdout(@NotNull String name) {
        final ru.pml.api.logging.v1.Logger base = ru.pml.api.logging.v1.Logger.stdout(name);
        return new Logger() {
            @Override public void debug(@NotNull String message) { base.debug(message); }
            @Override public void info(@NotNull String message) { base.info(message); }
            @Override public void warn(@NotNull String message) { base.warn(message); }
            @Override public void error(@NotNull String message, @org.jetbrains.annotations.Nullable Throwable cause) { base.error(message, cause); }
            @Override public @NotNull String name() { return base.name(); }
        };
    }
}
