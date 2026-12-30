package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Optional;
import java.util.UUID;

/**
 * Incoming network message.
 */
@Stable
public interface NetworkMessage {

    /** @return logical channel id */
    @NotNull Identifier channelId();

    /** @return raw payload bytes (never {@code null}) */
    byte @NotNull [] payload();

    /**
     * Platform sender handle (e.g. player). May be absent for local/server-originated messages.
     */
    @NotNull Optional<Object> senderHandle();

    /** @return sender name when known */
    @NotNull Optional<String> senderName();

    /** @return sender UUID when known */
    @NotNull Optional<UUID> senderUuid();

    /** @return side that received/handles this message */
    @NotNull NetworkSide side();
}
