package ru.pml.core.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.registry.v1.RegistryEntry;
import ru.pml.api.registry.v1.ResourceKey;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

final class SimpleRegistryEntry<T> implements RegistryEntry<T> {
    private final ResourceKey<T> key;
    private final Supplier<? extends T> supplier;
    private volatile T value;
    private volatile boolean bound;

    SimpleRegistryEntry(ResourceKey<T> key, Supplier<? extends T> supplier) {
        this.key = Objects.requireNonNull(key, "key");
        this.supplier = Objects.requireNonNull(supplier, "supplier");
    }

    @Override public @NotNull ResourceKey<T> key() { return key; }

    @Override
    public @NotNull T get() {
        T v = value;
        if (v == null) {
            synchronized (this) {
                v = value;
                if (v == null) {
                    v = supplier.get();
                    if (v == null) throw new IllegalStateException("Registry supplier returned null for " + key);
                    value = v;
                    bound = true;
                }
            }
        }
        return v;
    }

    @Override public @NotNull Optional<T> getOptional() {
        try { return Optional.of(get()); } catch (Throwable t) { return Optional.empty(); }
    }

    @Override public boolean isBound() { return bound; }
}
