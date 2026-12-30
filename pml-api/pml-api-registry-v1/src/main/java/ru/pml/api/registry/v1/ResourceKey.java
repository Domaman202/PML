package ru.pml.api.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Objects;

/**
 * Типизированный ключ ресурса в реестре (registry + entry id).
 */
@Stable
public final class ResourceKey<T> {
    private final Identifier registry;
    private final Identifier id;

    private ResourceKey(Identifier registry, Identifier id) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.id = Objects.requireNonNull(id, "id");
    }

    public static <T> @NotNull ResourceKey<T> of(@NotNull Identifier registry, @NotNull Identifier id) {
        return new ResourceKey<T>(registry, id);
    }

    public static <T> @NotNull ResourceKey<T> of(@NotNull Identifier registry, @NotNull String namespace, @NotNull String path) {
        return new ResourceKey<T>(registry, Identifier.of(namespace, path));
    }

    public @NotNull Identifier registry() { return registry; }
    public @NotNull Identifier id() { return id; }

    /** Удобная строка для логов/ошибок. */
    public @NotNull String asString() { return registry + "/" + id; }

    @Override
    public String toString() { return asString(); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ResourceKey)) return false;
        ResourceKey<?> that = (ResourceKey<?>) o;
        return registry.equals(that.registry) && id.equals(that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(registry, id); }
}
