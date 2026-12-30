package ru.pml.api.capability.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Objects;

/**
 * Типизированный ключ capability.
 *
 * @param <T> тип значения capability
 */
@Stable
public final class Capability<T> {
    private final Identifier id;
    private final Class<T> type;

    private Capability(Identifier id, Class<T> type) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
    }

    /**
     * Создаёт capability-ключ.
     *
     * @param id стабильный идентификатор
     * @param type класс значения
     */
    public static <T> @NotNull Capability<T> of(@NotNull Identifier id, @NotNull Class<T> type) {
        return new Capability<T>(id, type);
    }

    /** @return идентификатор capability. */
    public @NotNull Identifier id() { return id; }

    /** @return класс значения capability. */
    public @NotNull Class<T> type() { return type; }

    /** @return true если значение совместимо с типом capability. */
    public boolean isInstance(Object value) { return type.isInstance(value); }

    /**
     * Приводит значение к типу capability.
     *
     * @throws ClassCastException если значение несовместимо
     */
    public @NotNull T cast(Object value) { return type.cast(value); }

    @Override public String toString() { return "Capability{" + id + ", " + type.getName() + '}'; }
    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Capability)) return false;
        Capability<?> that = (Capability<?>) o;
        return id.equals(that.id) && type.equals(that.type);
    }
    @Override public int hashCode() { return Objects.hash(id, type); }
}
