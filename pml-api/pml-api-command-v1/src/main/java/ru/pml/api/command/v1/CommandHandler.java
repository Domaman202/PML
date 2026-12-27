package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

/**
 * Command executor.
 */
@FunctionalInterface
public interface CommandHandler {
    /**
     * Executes command.
     *
     * @param context command context
     * @throws Exception on failure (dispatcher will report it)
     */
    void execute(@NotNull CommandContext context) throws Exception;
}
