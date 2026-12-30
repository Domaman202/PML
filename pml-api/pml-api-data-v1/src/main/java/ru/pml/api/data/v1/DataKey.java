package ru.pml.api.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Objects;

/**
 * Типизированный ключ для persistent data.
 *
 * @param <T> тип значения
 */
@Stable
public final class DataKey<T> {
    private final Identifier id;
    private final DataCodec<T> codec;

    private DataKey(Identifier id, DataCodec<T> codec) {
        this.id = Objects.requireNonNull(id, "id");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    /**
     * Создаёт ключ.
     *
     * @param id стабильный идентификатор (namespace определяет владельца)
     * @param codec кодек значения
     */
    public static <T> @NotNull DataKey<T> of(@NotNull Identifier id, @NotNull DataCodec<T> codec) {
        return new DataKey<T>(id, codec);
    }

    /** @return идентификатор ключа. */
    public @NotNull Identifier id() { return id; }

    /** @return кодек значения. */
    public @NotNull DataCodec<T> codec() { return codec; }

    @Override public String toString() { return "DataKey{" + id + '}'; }
}
