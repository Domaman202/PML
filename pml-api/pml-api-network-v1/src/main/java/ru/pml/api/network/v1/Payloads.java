package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Small payload helpers and codecs.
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

    public static @NotNull PayloadCodec<byte[]> bytes() {
        return new PayloadCodec<byte[]>() {
            @Override public byte @NotNull [] encode(byte @NotNull [] value) { return copy(value); }
            @Override public byte @NotNull [] decode(byte @NotNull [] payload) { return copy(payload); }
        };
    }

    public static @NotNull PayloadCodec<String> utf8String() {
        return new PayloadCodec<String>() {
            @Override public byte @NotNull [] encode(@NotNull String value) { return Payloads.utf8(value); }
            @Override public @NotNull String decode(byte @NotNull [] payload) { return Payloads.utf8(payload); }
        };
    }

    public static @NotNull PayloadCodec<Boolean> bool() {
        return new PayloadCodec<Boolean>() {
            @Override public byte @NotNull [] encode(@NotNull Boolean value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                return new byte[] { (byte) (value.booleanValue() ? 1 : 0) };
            }
            @Override public @NotNull Boolean decode(byte @NotNull [] payload) {
                if (payload == null || payload.length < 1) throw new IllegalArgumentException("bool payload is empty");
                return Boolean.valueOf(payload[0] != 0);
            }
        };
    }

    public static @NotNull PayloadCodec<Integer> int32() {
        return new PayloadCodec<Integer>() {
            @Override public byte @NotNull [] encode(@NotNull Integer value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                try {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream(4);
                    DataOutputStream out = new DataOutputStream(baos);
                    out.writeInt(value.intValue());
                    out.flush();
                    return baos.toByteArray();
                } catch (IOException e) { throw new RuntimeException(e); }
            }
            @Override public @NotNull Integer decode(byte @NotNull [] payload) {
                try { return Integer.valueOf(new DataInputStream(new ByteArrayInputStream(payload)).readInt()); }
                catch (IOException e) { throw new RuntimeException(e); }
            }
        };
    }

    public static @NotNull PayloadCodec<Long> int64() {
        return new PayloadCodec<Long>() {
            @Override public byte @NotNull [] encode(@NotNull Long value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                try {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream(8);
                    DataOutputStream out = new DataOutputStream(baos);
                    out.writeLong(value.longValue());
                    out.flush();
                    return baos.toByteArray();
                } catch (IOException e) { throw new RuntimeException(e); }
            }
            @Override public @NotNull Long decode(byte @NotNull [] payload) {
                try { return Long.valueOf(new DataInputStream(new ByteArrayInputStream(payload)).readLong()); }
                catch (IOException e) { throw new RuntimeException(e); }
            }
        };
    }

    public static @NotNull PayloadCodec<UUID> uuid() {
        return new PayloadCodec<UUID>() {
            @Override public byte @NotNull [] encode(@NotNull UUID value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                try {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream(16);
                    DataOutputStream out = new DataOutputStream(baos);
                    out.writeLong(value.getMostSignificantBits());
                    out.writeLong(value.getLeastSignificantBits());
                    out.flush();
                    return baos.toByteArray();
                } catch (IOException e) { throw new RuntimeException(e); }
            }
            @Override public @NotNull UUID decode(byte @NotNull [] payload) {
                try {
                    DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
                    return new UUID(in.readLong(), in.readLong());
                } catch (IOException e) { throw new RuntimeException(e); }
            }
        };
    }

    public static @NotNull PayloadCodec<Identifier> identifier() {
        return new PayloadCodec<Identifier>() {
            @Override public byte @NotNull [] encode(@NotNull Identifier value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                return utf8(value.toString());
            }
            @Override public @NotNull Identifier decode(byte @NotNull [] payload) {
                return Identifier.of(utf8(payload));
            }
        };
    }

    public static <T> @NotNull PayloadCodec<Optional<T>> optional(@NotNull final PayloadCodec<T> inner) {
        if (inner == null) throw new IllegalArgumentException("inner must not be null");
        return new PayloadCodec<Optional<T>>() {
            @Override public byte @NotNull [] encode(@NotNull Optional<T> value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                if (!value.isPresent()) return new byte[] {0};
                try {
                    byte[] innerBytes = inner.encode(value.get());
                    ByteArrayOutputStream baos = new ByteArrayOutputStream(innerBytes.length + 5);
                    DataOutputStream out = new DataOutputStream(baos);
                    out.writeByte(1);
                    out.writeInt(innerBytes.length);
                    out.write(innerBytes);
                    out.flush();
                    return baos.toByteArray();
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
            @Override public @NotNull Optional<T> decode(byte @NotNull [] payload) {
                try {
                    if (payload == null || payload.length == 0) return Optional.empty();
                    DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
                    int present = in.readUnsignedByte();
                    if (present == 0) return Optional.empty();
                    int len = in.readInt();
                    if (len < 0) throw new IOException("Negative length: " + len);
                    byte[] innerBytes = new byte[len];
                    in.readFully(innerBytes);
                    return Optional.of(inner.decode(innerBytes));
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
        };
    }

    public static <T> @NotNull PayloadCodec<List<T>> list(@NotNull final PayloadCodec<T> inner) {
        if (inner == null) throw new IllegalArgumentException("inner must not be null");
        return new PayloadCodec<List<T>>() {
            @Override public byte @NotNull [] encode(@NotNull List<T> value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                try {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    DataOutputStream out = new DataOutputStream(baos);
                    out.writeInt(value.size());
                    for (T item : value) {
                        byte[] bytes = inner.encode(item);
                        out.writeInt(bytes.length);
                        out.write(bytes);
                    }
                    out.flush();
                    return baos.toByteArray();
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
            @Override public @NotNull List<T> decode(byte @NotNull [] payload) {
                try {
                    DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
                    int size = in.readInt();
                    if (size < 0) throw new IOException("Negative list size: " + size);
                    List<T> out = new ArrayList<T>(size);
                    for (int i = 0; i < size; i++) {
                        int len = in.readInt();
                        if (len < 0) throw new IOException("Negative item length: " + len);
                        byte[] bytes = new byte[len];
                        in.readFully(bytes);
                        out.add(inner.decode(bytes));
                    }
                    return out;
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
        };
    }

    /** Версионированный codec: [int version][inner payload]. */
    public static <T> @NotNull PayloadCodec<Versioned<T>> versioned(final int version, @NotNull final PayloadCodec<T> inner) {
        if (inner == null) throw new IllegalArgumentException("inner must not be null");
        return new PayloadCodec<Versioned<T>>() {
            @Override public byte @NotNull [] encode(@NotNull Versioned<T> value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                try {
                    byte[] innerBytes = inner.encode(value.value());
                    ByteArrayOutputStream baos = new ByteArrayOutputStream(innerBytes.length + 4);
                    DataOutputStream out = new DataOutputStream(baos);
                    out.writeInt(value.version());
                    out.write(innerBytes);
                    out.flush();
                    return baos.toByteArray();
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
            @Override public @NotNull Versioned<T> decode(byte @NotNull [] payload) {
                try {
                    DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
                    int v = in.readInt();
                    byte[] rest = readRemaining(in);
                    if (v != version) {
                        throw new IllegalArgumentException("Unsupported payload version " + v + ", expected " + version);
                    }
                    return new Versioned<T>(v, inner.decode(rest));
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
        };
    }

    /** Map codec (порядок сохраняется). */
    public static <K, V> @NotNull PayloadCodec<java.util.Map<K, V>> map(@NotNull final PayloadCodec<K> keyCodec,
                                                                         @NotNull final PayloadCodec<V> valueCodec) {
        if (keyCodec == null) throw new IllegalArgumentException("keyCodec must not be null");
        if (valueCodec == null) throw new IllegalArgumentException("valueCodec must not be null");
        return new PayloadCodec<java.util.Map<K, V>>() {
            @Override public byte @NotNull [] encode(@NotNull java.util.Map<K, V> value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                try {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    DataOutputStream out = new DataOutputStream(baos);
                    out.writeInt(value.size());
                    for (java.util.Map.Entry<K, V> e : value.entrySet()) {
                        byte[] k = keyCodec.encode(e.getKey());
                        byte[] v = valueCodec.encode(e.getValue());
                        out.writeInt(k.length); out.write(k);
                        out.writeInt(v.length); out.write(v);
                    }
                    out.flush();
                    return baos.toByteArray();
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
            @Override public @NotNull java.util.Map<K, V> decode(byte @NotNull [] payload) {
                try {
                    DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
                    int size = in.readInt();
                    if (size < 0) throw new IOException("Negative map size: " + size);
                    java.util.LinkedHashMap<K, V> out = new java.util.LinkedHashMap<K, V>(size);
                    for (int i = 0; i < size; i++) {
                        int kl = in.readInt(); if (kl < 0) throw new IOException("Negative key length: " + kl);
                        byte[] kb = new byte[kl]; in.readFully(kb);
                        int vl = in.readInt(); if (vl < 0) throw new IOException("Negative value length: " + vl);
                        byte[] vb = new byte[vl]; in.readFully(vb);
                        out.put(keyCodec.decode(kb), valueCodec.decode(vb));
                    }
                    return out;
                } catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new RuntimeException(e); }
            }
        };
    }

    /** Enum codec по имени (стабильно для wire). */
    public static <E extends Enum<E>> @NotNull PayloadCodec<E> enumByName(@NotNull final Class<E> type) {
        if (type == null) throw new IllegalArgumentException("type must not be null");
        return new PayloadCodec<E>() {
            @Override public byte @NotNull [] encode(@NotNull E value) {
                if (value == null) throw new IllegalArgumentException("value must not be null");
                return utf8(value.name());
            }
            @Override public @NotNull E decode(byte @NotNull [] payload) {
                return Enum.valueOf(type, utf8(payload));
            }
        };
    }

    private static byte[] readRemaining(DataInputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[256];
        int r;
        while ((r = in.read(buf)) >= 0) baos.write(buf, 0, r);
        return baos.toByteArray();
    }
}
