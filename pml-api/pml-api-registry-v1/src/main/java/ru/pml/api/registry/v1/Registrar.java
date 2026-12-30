package ru.pml.api.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.function.Supplier;

/** Портируемый регистратор объектов в конкретный реестр. */
@Stable
public interface Registrar<T> {
    @NotNull Identifier registryId();

    /**
     * Регистрирует объект.
     * @throws IllegalStateException если реестр заморожен/регистрация не поддерживается на текущей фазе
     * @throws IllegalArgumentException если id/значение невалидны
     */
    @NotNull RegistryEntry<T> register(@NotNull Identifier id, @NotNull Supplier<? extends T> supplier);

    /** Быстрый helper для уже созданного значения. */
    default @NotNull RegistryEntry<T> register(@NotNull Identifier id, @NotNull final T value) {
        if (value == null) throw new IllegalArgumentException("value must not be null");
        return register(id, new Supplier<T>() {
            @Override public T get() { return value; }
        });
    }

    /** @return true если регистрация сейчас разрешена (best-effort). */
    default boolean canRegister() { return !isFrozen(); }

    /** @return true если реестр заморожен для новых записей. */
    default boolean isFrozen() { return false; }
}
