package ru.pml.core.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Shared wire format for PML network transport (cross-platform).
 *
 * <p>Format: [int channelUtf8Len][channelUtf8Bytes][int payloadLen][payloadBytes].</p>
 */
public final class PmlNetWire {
    public static final Identifier WIRE_CHANNEL = Identifier.of("pml:net");
    /** Internal logical channel used for PML network handshake/capabilities exchange. */
    public static final Identifier HANDSHAKE_CHANNEL = Identifier.of("pml:handshake");

    private PmlNetWire() {}

    public static byte @NotNull [] encode(@NotNull Identifier channelId, byte @NotNull [] payload) {
        if (channelId == null) throw new IllegalArgumentException("channelId must not be null");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        try {
            byte[] ch = channelId.toString().getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream baos = new ByteArrayOutputStream(ch.length + payload.length + 8);
            DataOutputStream out = new DataOutputStream(baos);
            out.writeInt(ch.length);
            out.write(ch);
            out.writeInt(payload.length);
            out.write(payload);
            out.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to encode PML network payload", e);
        }
    }

    public static @NotNull Decoded decode(byte @NotNull [] message) {
        if (message == null) throw new IllegalArgumentException("message must not be null");
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
            int chLen = in.readInt();
            if (chLen < 0 || chLen > 32767) throw new IOException("Bad channel length: " + chLen);
            byte[] ch = new byte[chLen];
            in.readFully(ch);
            int len = in.readInt();
            if (len < 0) throw new IOException("Negative payload length: " + len);
            byte[] payload = new byte[len];
            in.readFully(payload);
            return new Decoded(Identifier.of(new String(ch, StandardCharsets.UTF_8)), payload);
        } catch (IOException e) {
            throw new RuntimeException("Failed to decode PML network payload", e);
        }
    }

    public static final class Decoded {
        private final Identifier channel;
        private final byte[] payload;

        public Decoded(@NotNull Identifier channel, byte @NotNull [] payload) {
            this.channel = channel;
            this.payload = payload;
        }

        public @NotNull Identifier channel() { return channel; }
        public byte @NotNull [] payload() { return payload; }
    }
}
