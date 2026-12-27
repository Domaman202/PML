package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.loader.api.Logger;

import java.io.PrintStream;

/** Логгер по умолчанию поверх обычных PrintStream. */
public final class StreamLogger implements Logger {

    private final @NotNull PrintStream out;
    private final @NotNull PrintStream err;

    /**
     * Создаёт логгер.
     *
     * @param out поток для debug/info (не {@code null})
     * @param err поток для warn/error (не {@code null})
     */
    public StreamLogger(@NotNull PrintStream out, @NotNull PrintStream err) {
        this.out = out;
        this.err = err;
    }

    @Override
    public void debug(@NotNull String message) {
        out.println("[PML][DEBUG] " + message);
    }

    @Override
    public void info(@NotNull String message) {
        out.println("[PML][INFO] " + message);
    }

    @Override
    public void warn(@NotNull String message) {
        err.println("[PML][WARN] " + message);
    }

    @Override
    public void error(@NotNull String message, @Nullable Throwable cause) {
        err.println("[PML][ERROR] " + message);
        if (cause != null) {
            cause.printStackTrace(err);
        }
    }
}
