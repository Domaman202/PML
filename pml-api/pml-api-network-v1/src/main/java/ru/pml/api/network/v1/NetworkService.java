package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Cross-platform networking abstraction (identifier-based channels).
 */
@Stable
public interface NetworkService {

    static @NotNull NetworkService of(@NotNull PlatformContext ctx) {
        return ctx.service(NetworkService.class);
    }

    static @NotNull Optional<NetworkService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(NetworkService.class);
    }

    /**
     * Registers a handler for a logical channel (replaces existing).
     */
    void register(@NotNull String channelId, @NotNull NetworkHandler handler);

    /**
     * Unregisters a channel handler.
     *
     * @return {@code true} if a handler was removed
     */
    boolean unregister(@NotNull String channelId);

    /**
     * Sends a payload to a specific player (server-side).
     *
     * @param playerHandle platform player handle
     * @param channelId    logical channel id
     * @param payload      raw payload
     */
    void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload);

    /**
     * Broadcasts a payload to connected players (server-side).
     */
    void broadcast(@NotNull String channelId, byte @NotNull [] payload);

    /**
     * Sends a payload to the server (client-side).
     */
    default void sendToServer(@NotNull String channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("sendToServer is not supported on this side/implementation");
    }
}
