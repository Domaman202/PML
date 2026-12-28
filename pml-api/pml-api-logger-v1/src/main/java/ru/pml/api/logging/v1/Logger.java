package ru.pml.api.logging.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

/**
 * Единый API логгера PML.
 *
 * <p>Минимальный, не зависящий от платформы контракт логирования для модов и адаптеров.</p>
 */
@Stable
@AnyThread
public interface Logger {

    /** Логирует debug-сообщение. */
    void debug(@NotNull String message);

    /** Логирует info-сообщение. */
    void info(@NotNull String message);

    /** Логирует warning-сообщение. */
    void warn(@NotNull String message);

    /** Логирует error-сообщение. */
    void error(@NotNull String message, @Nullable Throwable cause);

    /** Логирует debug-сообщение с исключением. */
    default void debug(@NotNull String message, @Nullable Throwable cause) {
        if (cause == null) {
            debug(message);
        } else {
            debug(message + " (" + cause + ")");
        }
    }

    /** Логирует warning-сообщение с исключением. */
    default void warn(@NotNull String message, @Nullable Throwable cause) {
        if (cause == null) {
            warn(message);
        } else {
            warn(message + " (" + cause + ")");
        }
    }

    /** Логирует error-сообщение без исключения. */
    default void error(@NotNull String message) {
        error(message, null);
    }

    /** @return имя логгера/компонента */
    default @NotNull String name() {
        return "PML";
    }

    /** Возвращает именованный логгер с тем же backend'ом. */
    default @NotNull Logger named(@NotNull String name) {
        final Logger self = this;
        final String n = (name == null || name.trim().isEmpty()) ? self.name() : name.trim();
        return new Logger() {
            @Override public void debug(@NotNull String message) { self.debug("[" + n + "] " + message); }
            @Override public void info(@NotNull String message) { self.info("[" + n + "] " + message); }
            @Override public void warn(@NotNull String message) { self.warn("[" + n + "] " + message); }
            @Override public void error(@NotNull String message, @Nullable Throwable cause) { self.error("[" + n + "] " + message, cause); }
            @Override public void debug(@NotNull String message, @Nullable Throwable cause) { self.debug("[" + n + "] " + message, cause); }
            @Override public void warn(@NotNull String message, @Nullable Throwable cause) { self.warn("[" + n + "] " + message, cause); }
            @Override public @NotNull String name() { return n; }
            @Override public @NotNull Logger named(@NotNull String child) {
                String c = (child == null || child.trim().isEmpty()) ? n : child.trim();
                return self.named(c);
            }
        };
    }

    /** Простой fallback-логгер в stdout/stderr. */
    static @NotNull Logger stdout() {
        return stdout("PML");
    }

    /** Простой fallback-логгер в stdout/stderr с именем компонента. */
    static @NotNull Logger stdout(@NotNull String name) {
        final String n = (name == null || name.trim().isEmpty()) ? "PML" : name.trim();
        return new Logger() {
            private String p(String level) { return "[PML][" + level + "][" + n + "] "; }
            @Override public void debug(@NotNull String message) { System.out.println(p("DEBUG") + message); }
            @Override public void info(@NotNull String message) { System.out.println(p("INFO") + message); }
            @Override public void warn(@NotNull String message) { System.err.println(p("WARN") + message); }
            @Override public void error(@NotNull String message, @Nullable Throwable cause) {
                System.err.println(p("ERROR") + message);
                if (cause != null) cause.printStackTrace(System.err);
            }
            @Override public @NotNull String name() { return n; }
            @Override public @NotNull Logger named(@NotNull String child) { return stdout(child); }
        };
    }

    /** Создаёт stdout-логгер с именем компонента. */
    static @NotNull Logger get(@NotNull String name) {
        return stdout(name);
    }
}
