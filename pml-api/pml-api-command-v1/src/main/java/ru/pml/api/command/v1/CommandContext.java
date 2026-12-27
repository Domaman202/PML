package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Execution context for a command.
 */
public interface CommandContext {

    /** @return command sender (never {@code null}) */
    @NotNull CommandSender sender();

    /** @return root command label used (never {@code null}) */
    @NotNull String label();

    /** @return command path (root + selected subcommands), never {@code null} */
    @NotNull List<String> path();

    /** @return raw argument tokens after the matched command path (never {@code null}) */
    @NotNull List<String> args();

    /** @return raw argument string after the matched command path (never {@code null}) */
    @NotNull String rawArgs();

    /** @return argument by index or {@code null} */
    default @Nullable String arg(int index) {
        List<String> args = args();
        if (index < 0 || index >= args.size()) return null;
        return args.get(index);
    }

    /** @return argument by index or fallback */
    default @NotNull String arg(int index, @NotNull String fallback) {
        String v = arg(index);
        return v != null ? v : fallback;
    }

    /** Sends a message to sender. */
    default void reply(@NotNull String message) {
        sender().sendMessage(message);
    }
}
