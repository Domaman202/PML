package ru.pml.loader.agent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.loader.api.Logger;

/** Логгер агента до того, как поднимется PlatformContext. */
public final class AgentLogger implements Logger {

    @Override
    public void debug(@NotNull String message) {
        System.out.println("[PML agent][DEBUG] " + message);
    }

    @Override
    public void info(@NotNull String message) {
        System.out.println("[PML agent][INFO] " + message);
    }

    @Override
    public void warn(@NotNull String message) {
        System.err.println("[PML agent][WARN] " + message);
    }

    @Override
    public void error(@NotNull String message, @Nullable Throwable cause) {
        System.err.println("[PML agent][ERROR] " + message);
        if (cause != null) {
            cause.printStackTrace(System.err);
        }
    }
}
