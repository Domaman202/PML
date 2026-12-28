package ru.pml.core.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.network.v1.NetworkCapabilities;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Internal handshake payload codec for PML networking.
 */
public final class PmlNetHandshake {
    private static final int MAGIC = 0x504D4C48; // "PMLH"
    private static final int FORMAT = 1;

    private PmlNetHandshake() {}

    public static byte @NotNull [] encode(@NotNull NetworkCapabilities caps) {
        if (caps == null) throw new IllegalArgumentException("caps must not be null");
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(baos);
            out.writeInt(MAGIC);
            out.writeInt(FORMAT);
            out.writeInt(caps.protocolVersion());
            List<String> list = new ArrayList<String>(caps.capabilities());
            out.writeInt(list.size());
            for (String c : list) {
                byte[] b = c.getBytes(StandardCharsets.UTF_8);
                out.writeInt(b.length);
                out.write(b);
            }
            out.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to encode PML handshake", e);
        }
    }

    public static @NotNull NetworkCapabilities decode(byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
            int magic = in.readInt();
            if (magic != MAGIC) throw new IOException("Bad handshake magic: " + Integer.toHexString(magic));
            int format = in.readInt();
            if (format != FORMAT) throw new IOException("Unsupported handshake format: " + format);
            int protocolVersion = in.readInt();
            int count = in.readInt();
            if (count < 0 || count > 4096) throw new IOException("Bad capabilities count: " + count);
            List<String> caps = new ArrayList<String>(count);
            for (int i = 0; i < count; i++) {
                int len = in.readInt();
                if (len < 0 || len > 65535) throw new IOException("Bad capability length: " + len);
                byte[] b = new byte[len];
                in.readFully(b);
                caps.add(new String(b, StandardCharsets.UTF_8));
            }
            return NetworkCapabilities.of(protocolVersion, caps);
        } catch (IOException e) {
            throw new RuntimeException("Failed to decode PML handshake", e);
        }
    }
}
