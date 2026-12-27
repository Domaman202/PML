package ru.pml.core.network.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.network.v1.NetworkMessage;
import ru.pml.api.network.v1.NetworkSide;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/**
 * Simple immutable network message.
 */
public final class SimpleNetworkMessage implements NetworkMessage {

    private final String channelId;
    private final byte[] payload;
    private final Object senderHandle;
    private final String senderName;
    private final UUID senderUuid;
    private final NetworkSide side;

    public SimpleNetworkMessage(@NotNull String channelId,
                                byte @NotNull [] payload,
                                @Nullable Object senderHandle,
                                @Nullable String senderName,
                                @Nullable UUID senderUuid,
                                @NotNull NetworkSide side) {
        if (channelId == null || channelId.trim().isEmpty()) {
            throw new IllegalArgumentException("channelId must not be null/empty");
        }
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (side == null) throw new IllegalArgumentException("side must not be null");
        this.channelId = channelId;
        this.payload = Arrays.copyOf(payload, payload.length);
        this.senderHandle = senderHandle;
        this.senderName = senderName;
        this.senderUuid = senderUuid;
        this.side = side;
    }

    public static @NotNull SimpleNetworkMessage incoming(@NotNull String channelId,
                                                         byte @NotNull [] payload,
                                                         @NotNull NetworkSide side) {
        return new SimpleNetworkMessage(channelId, payload, null, null, null, side);
    }

    @Override
    public @NotNull String channelId() {
        return channelId;
    }

    @Override
    public byte @NotNull [] payload() {
        return Arrays.copyOf(payload, payload.length);
    }

    @Override
    public @NotNull Optional<Object> senderHandle() {
        return Optional.ofNullable(senderHandle);
    }

    @Override
    public @NotNull Optional<String> senderName() {
        return Optional.ofNullable(senderName);
    }

    @Override
    public @NotNull Optional<UUID> senderUuid() {
        return Optional.ofNullable(senderUuid);
    }

    @Override
    public @NotNull NetworkSide side() {
        return side;
    }
}
