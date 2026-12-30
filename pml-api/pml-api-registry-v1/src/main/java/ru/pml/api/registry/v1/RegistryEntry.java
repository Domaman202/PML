package ru.pml.api.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/** Зарегистрированная запись реестра (ленивый доступ к значению). */
@Stable
public interface RegistryEntry<T> extends Supplier<T> {
    @NotNull ResourceKey<T> key();

    default @NotNull Identifier id() { return key().id(); }

    /** Значение записи; может бросить если запись не bound/не доступна на платформе. */
    @Override
    @NotNull T get();

    /** Безопасное получение значения. */
    @NotNull Optional<T> getOptional();

    /** @return true если значение уже связано/доступно. */
    boolean isBound();

    default @NotNull T orElse(@NotNull T fallback) {
        Objects.requireNonNull(fallback, "fallback");
        Optional<T> v = getOptional();
        return v.isPresent() ? v.get() : fallback;
    }

    default @NotNull T orThrow() {
        return get();
    }
}
