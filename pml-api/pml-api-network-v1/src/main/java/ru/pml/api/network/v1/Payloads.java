package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;

/**
 * Small payload helpers.
 */
public final class Payloads {

    private Payloads() {
    }

    public static byte @NotNull [] utf8(@NotNull String value) {
        if (value == null) throw new IllegalArgumentException("value must not be null");
        return value.getBytes(StandardCharsets.UTF_8);
    }

    public static @NotNull String utf8(byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        return new String(payload, StandardCharsets.UTF_8);
    }

    public static byte @NotNull [] empty() {
        return new byte[0];
    }

    public static byte @NotNull [] copy(byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        byte[] out = new byte[payload.length];
        System.arraycopy(payload, 0, out, 0, payload.length);
        return out;
    }

    /**
     * Кодек UTF-8 строк.
     *
     * @return codec строк (не {@code null})
     */
    public static @NotNull PayloadCodec<String> utf8String() {
        return new PayloadCodec<String>() {
            @Override
            public byte @NotNull [] encode(@NotNull String value) {
                return Payloads.utf8(value);
            }

            @Override
            public @NotNull String decode(byte @NotNull [] payload) {
                return Payloads.utf8(payload);
            }
        };
    }
}
