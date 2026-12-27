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
}
