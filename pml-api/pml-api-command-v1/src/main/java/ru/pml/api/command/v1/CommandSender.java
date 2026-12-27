package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

/**
 * Platform-neutral command sender.
 */
@Stable
public interface CommandSender {

    /** @return sender name (never {@code null}) */
    @NotNull String name();

    /** Sends a plain text message to this sender. */
    void sendMessage(@NotNull String message);

    /**
     * Checks a permission node.
     *
     * @param permission permission node (may be {@code null}/empty = allowed)
     * @return {@code true} if allowed
     */
    boolean hasPermission(@Nullable String permission);

    /** @return {@code true} for console/server sender */
    boolean isConsole();

    /** @return {@code true} for player sender */
    default boolean isPlayer() {
        return !isConsole();
    }

    /** @return native platform handle, if any */
    default @Nullable Object nativeHandle() {
        return null;
    }
}
