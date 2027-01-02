package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

import java.io.IOException;

/**
 * Simple codec for typed payloads.
 *
 * @param <T> payload type
 */
@Stable
public interface PayloadCodec<T> {

    byte @NotNull [] encode(@NotNull T value) throws IOException;

    @NotNull T decode(byte @NotNull [] payload) throws IOException;
}
