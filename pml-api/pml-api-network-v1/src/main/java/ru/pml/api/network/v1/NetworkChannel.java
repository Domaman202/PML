package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Objects;

/**
 * Типизированный дескриптор канала (id + codec + direction).
 *
 * @param <T> тип payload
 */
@Stable
public final class NetworkChannel<T> {

    private final Identifier id;
    private final PayloadCodec<T> codec;
    private final NetworkDirection direction;

    private NetworkChannel(@NotNull Identifier id, @NotNull PayloadCodec<T> codec, @NotNull NetworkDirection direction) {
        this.id = Objects.requireNonNull(id, "id");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.direction = Objects.requireNonNull(direction, "direction");
    }

    public static @NotNull <T> NetworkChannel<T> of(@NotNull Identifier id,
                                                    @NotNull PayloadCodec<T> codec,
                                                    @NotNull NetworkDirection direction) {
        return new NetworkChannel<T>(id, codec, direction);
    }

    public static @NotNull <T> NetworkChannel<T> bidirectional(@NotNull Identifier id, @NotNull PayloadCodec<T> codec) {
        return of(id, codec, NetworkDirection.BIDIRECTIONAL);
    }

    public static @NotNull <T> NetworkChannel<T> clientToServer(@NotNull Identifier id, @NotNull PayloadCodec<T> codec) {
        return of(id, codec, NetworkDirection.CLIENT_TO_SERVER);
    }

    public static @NotNull <T> NetworkChannel<T> serverToClient(@NotNull Identifier id, @NotNull PayloadCodec<T> codec) {
        return of(id, codec, NetworkDirection.SERVER_TO_CLIENT);
    }

    public @NotNull Identifier id() { return id; }

    public @NotNull PayloadCodec<T> codec() { return codec; }

    public @NotNull NetworkDirection direction() { return direction; }

    @Override
    public String toString() {
        return "NetworkChannel{" + id + ", " + direction + "}";
    }
}
