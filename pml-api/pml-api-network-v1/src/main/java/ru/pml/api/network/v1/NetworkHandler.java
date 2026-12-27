package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/**
 * Handler for incoming messages on a channel.
 */
@Stable
@FunctionalInterface
public interface NetworkHandler {

    /**
     * Called when a message is received.
     *
     * @param message incoming message
     */
    void onMessage(@NotNull NetworkMessage message) throws Exception;
}
