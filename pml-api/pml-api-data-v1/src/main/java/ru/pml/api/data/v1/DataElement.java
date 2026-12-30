package ru.pml.api.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Переносимое data-значение (без зависимости от MC NBT/платформенных типов).
 *
 * <p>Экземпляр иммутабелен с точки зрения API: bytes/list/map копируются при создании,
 * а list/map возвращаются как неизменяемые представления.</p>
 */
@Stable
public final class DataElement {
    private static final DataElement NULL = new DataElement(DataType.NULL, null);

    private final DataType type;
    private final Object value;

    private DataElement(DataType type, Object value) {
        this.type = Objects.requireNonNull(type, "type");
        this.value = value;
    }

    /** @return singleton NULL-элемент. */
    public static @NotNull DataElement ofNull() { return NULL; }

    /** Создаёт строковый элемент. */
    public static @NotNull DataElement ofString(@NotNull String value) { return new DataElement(DataType.STRING, Objects.requireNonNull(value, "value")); }

    /** Создаёт boolean-элемент. */
    public static @NotNull DataElement ofBoolean(boolean value) { return new DataElement(DataType.BOOLEAN, Boolean.valueOf(value)); }

    /** Создаёт int32-элемент. */
    public static @NotNull DataElement ofInt(int value) { return new DataElement(DataType.INT, Integer.valueOf(value)); }

    /** Создаёт int64-элемент. */
    public static @NotNull DataElement ofLong(long value) { return new DataElement(DataType.LONG, Long.valueOf(value)); }

    /** Создаёт float32-элемент. */
    public static @NotNull DataElement ofFloat(float value) { return new DataElement(DataType.FLOAT, Float.valueOf(value)); }

    /** Создаёт float64-элемент. */
    public static @NotNull DataElement ofDouble(double value) { return new DataElement(DataType.DOUBLE, Double.valueOf(value)); }

    /**
     * Создаёт bytes-элемент (копирует массив).
     *
     * @throws IllegalArgumentException если value == null
     */
    public static @NotNull DataElement ofBytes(byte @NotNull [] value) {
        if (value == null) throw new IllegalArgumentException("value must not be null");
        return new DataElement(DataType.BYTES, Arrays.copyOf(value, value.length));
    }

    /**
     * Создаёт list-элемент (копирует список; элементы должны быть non-null).
     *
     * @throws IllegalArgumentException если value == null
     */
    public static @NotNull DataElement ofList(@NotNull List<DataElement> value) {
        if (value == null) throw new IllegalArgumentException("value must not be null");
        return new DataElement(DataType.LIST, Collections.unmodifiableList(new ArrayList<DataElement>(value)));
    }

    /**
     * Создаёт map-элемент (копирует map; ключи/значения должны быть non-null).
     *
     * @throws IllegalArgumentException если value == null
     */
    public static @NotNull DataElement ofMap(@NotNull Map<String, DataElement> value) {
        if (value == null) throw new IllegalArgumentException("value must not be null");
        return new DataElement(DataType.MAP, Collections.unmodifiableMap(new LinkedHashMap<String, DataElement>(value)));
    }

    /** @return фактический тип элемента. */
    public @NotNull DataType type() { return type; }

    /** @return true если это {@link DataType#NULL}. */
    public boolean isNull() { return type == DataType.NULL; }

    /** @return строковое значение. @throws IllegalStateException если тип не STRING */
    public @NotNull String asString() { require(DataType.STRING); return (String) value; }

    /** @return boolean значение. @throws IllegalStateException если тип не BOOLEAN */
    public boolean asBoolean() { require(DataType.BOOLEAN); return ((Boolean) value).booleanValue(); }

    /** @return int значение. @throws IllegalStateException если тип не INT */
    public int asInt() { require(DataType.INT); return ((Integer) value).intValue(); }

    /** @return long значение. @throws IllegalStateException если тип не LONG */
    public long asLong() { require(DataType.LONG); return ((Long) value).longValue(); }

    /** @return float значение. @throws IllegalStateException если тип не FLOAT */
    public float asFloat() { require(DataType.FLOAT); return ((Float) value).floatValue(); }

    /** @return double значение. @throws IllegalStateException если тип не DOUBLE */
    public double asDouble() { require(DataType.DOUBLE); return ((Double) value).doubleValue(); }

    /**
     * @return копия массива байт.
     * @throws IllegalStateException если тип не BYTES
     */
    public byte @NotNull [] asBytes() {
        require(DataType.BYTES);
        byte[] b = (byte[]) value;
        return Arrays.copyOf(b, b.length);
    }

    /**
     * @return неизменяемый список элементов.
     * @throws IllegalStateException если тип не LIST
     */
    @SuppressWarnings("unchecked")
    public @NotNull List<DataElement> asList() { require(DataType.LIST); return (List<DataElement>) value; }

    /**
     * @return неизменяемая map строковых ключей к элементам.
     * @throws IllegalStateException если тип не MAP
     */
    @SuppressWarnings("unchecked")
    public @NotNull Map<String, DataElement> asMap() { require(DataType.MAP); return (Map<String, DataElement>) value; }

    private void require(DataType expected) {
        if (type != expected) throw new IllegalStateException("Expected " + expected + " but was " + type);
    }

    @Override
    public String toString() { return "DataElement{" + type + "=" + (type == DataType.BYTES ? ("bytes[" + ((byte[]) value).length + "]") : value) + '}'; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DataElement)) return false;
        DataElement that = (DataElement) o;
        if (type != that.type) return false;
        if (type == DataType.BYTES) return Arrays.equals((byte[]) value, (byte[]) that.value);
        return Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        if (type == DataType.BYTES) return 31 * type.hashCode() + Arrays.hashCode((byte[]) value);
        return Objects.hash(type, value);
    }
}
