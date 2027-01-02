package ru.pml.api.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;

import java.io.IOException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Стандартные кодеки для переносимого data API. */
public final class DataCodecs {
    private DataCodecs() {}

    /** Кодек строки. */
    public static @NotNull DataCodec<String> string() {
        return new DataCodec<String>() {
            @Override public @NotNull DataElement encode(@NotNull String value) { return DataElement.ofString(value); }
            @Override public @NotNull String decode(@NotNull DataElement element) { return element.asString(); }
        };
    }

    /** Кодек boolean. */
    public static @NotNull DataCodec<Boolean> bool() {
        return new DataCodec<Boolean>() {
            @Override public @NotNull DataElement encode(@NotNull Boolean value) { return DataElement.ofBoolean(value.booleanValue()); }
            @Override public @NotNull Boolean decode(@NotNull DataElement element) { return Boolean.valueOf(element.asBoolean()); }
        };
    }

    /** Кодек int32. */
    public static @NotNull DataCodec<Integer> int32() {
        return new DataCodec<Integer>() {
            @Override public @NotNull DataElement encode(@NotNull Integer value) { return DataElement.ofInt(value.intValue()); }
            @Override public @NotNull Integer decode(@NotNull DataElement element) { return Integer.valueOf(element.asInt()); }
        };
    }

    /** Кодек int64. */
    public static @NotNull DataCodec<Long> int64() {
        return new DataCodec<Long>() {
            @Override public @NotNull DataElement encode(@NotNull Long value) { return DataElement.ofLong(value.longValue()); }
            @Override public @NotNull Long decode(@NotNull DataElement element) { return Long.valueOf(element.asLong()); }
        };
    }

    /** Кодек float32. */
    public static @NotNull DataCodec<Float> float32() {
        return new DataCodec<Float>() {
            @Override public @NotNull DataElement encode(@NotNull Float value) { return DataElement.ofFloat(value.floatValue()); }
            @Override public @NotNull Float decode(@NotNull DataElement element) { return Float.valueOf(element.asFloat()); }
        };
    }

    /** Кодек float64. */
    public static @NotNull DataCodec<Double> float64() {
        return new DataCodec<Double>() {
            @Override public @NotNull DataElement encode(@NotNull Double value) { return DataElement.ofDouble(value.doubleValue()); }
            @Override public @NotNull Double decode(@NotNull DataElement element) { return Double.valueOf(element.asDouble()); }
        };
    }

    /** Кодек массива байт. */
    public static @NotNull DataCodec<byte[]> bytes() {
        return new DataCodec<byte[]>() {
            @Override public @NotNull DataElement encode(byte @NotNull [] value) { return DataElement.ofBytes(value); }
            @Override public byte @NotNull [] decode(@NotNull DataElement element) { return element.asBytes(); }
        };
    }

    /** Кодек {@link Identifier} (хранится как строка). */
    public static @NotNull DataCodec<Identifier> identifier() {
        return new DataCodec<Identifier>() {
            @Override public @NotNull DataElement encode(@NotNull Identifier value) { return DataElement.ofString(value.toString()); }
            @Override public @NotNull Identifier decode(@NotNull DataElement element) { return Identifier.of(element.asString()); }
        };
    }

    /** Кодек UUID (хранится как строка). */
    public static @NotNull DataCodec<UUID> uuid() {
        return new DataCodec<UUID>() {
            @Override public @NotNull DataElement encode(@NotNull UUID value) { return DataElement.ofString(value.toString()); }
            @Override public @NotNull UUID decode(@NotNull DataElement element) { return UUID.fromString(element.asString()); }
        };
    }

    /**
     * Кодек списка значений.
     *
     * @param inner кодек элементов (non-null)
     */
    public static <T> @NotNull DataCodec<List<T>> list(@NotNull final DataCodec<T> inner) {
        Objects.requireNonNull(inner, "inner");
        return new DataCodec<List<T>>() {
            @Override public @NotNull DataElement encode(@NotNull List<T> value) throws IOException {
                List<DataElement> out = new ArrayList<DataElement>(value.size());
                for (T v : value) out.add(inner.encode(Objects.requireNonNull(v, "list element")));
                return DataElement.ofList(out);
            }
            @Override public @NotNull List<T> decode(@NotNull DataElement element) throws IOException {
                List<DataElement> in = element.asList();
                List<T> out = new ArrayList<T>(in.size());
                for (DataElement e : in) out.add(inner.decode(e));
                return out;
            }
        };
    }

    /**
     * Кодек map со строковыми ключами.
     *
     * @param valueCodec кодек значений (non-null)
     */
    public static <V> @NotNull DataCodec<Map<String, V>> stringMap(@NotNull final DataCodec<V> valueCodec) {
        Objects.requireNonNull(valueCodec, "valueCodec");
        return new DataCodec<Map<String, V>>() {
            @Override public @NotNull DataElement encode(@NotNull Map<String, V> value) throws IOException {
                LinkedHashMap<String, DataElement> out = new LinkedHashMap<String, DataElement>();
                for (Map.Entry<String, V> e : value.entrySet()) {
                    String k = Objects.requireNonNull(e.getKey(), "map key");
                    V v = Objects.requireNonNull(e.getValue(), "map value");
                    out.put(k, valueCodec.encode(v));
                }
                return DataElement.ofMap(out);
            }
            @Override public @NotNull Map<String, V> decode(@NotNull DataElement element) throws IOException {
                Map<String, DataElement> in = element.asMap();
                LinkedHashMap<String, V> out = new LinkedHashMap<String, V>();
                for (Map.Entry<String, DataElement> e : in.entrySet()) out.put(e.getKey(), valueCodec.decode(e.getValue()));
                return out;
            }
        };
    }
}
