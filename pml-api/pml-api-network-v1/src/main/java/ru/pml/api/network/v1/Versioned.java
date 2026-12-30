package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

import java.util.Objects;

/** Версионированный payload (для совместимости протоколов). */
@Stable
public final class Versioned<T> {
    private final int version;
    private final T value;

    public Versioned(int version, @NotNull T value) {
        this.version = version;
        this.value = Objects.requireNonNull(value, "value");
    }

    public static <T> @NotNull Versioned<T> of(int version, @NotNull T value) {
        return new Versioned<T>(version, value);
    }

    public int version() { return version; }
    public @NotNull T value() { return value; }

    @Override
    public String toString() {
        return "Versioned{v=" + version + ", value=" + value + '}';
    }
}
