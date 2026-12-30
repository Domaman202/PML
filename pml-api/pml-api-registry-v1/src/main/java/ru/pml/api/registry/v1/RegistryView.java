package ru.pml.api.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Collection;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

/** Read-only представление реестра. */
@Stable
public interface RegistryView<T> {
    @NotNull Identifier registryId();

    @NotNull Optional<T> get(@NotNull Identifier id);

    default boolean contains(@NotNull Identifier id) { return get(id).isPresent(); }

    default @NotNull T require(@NotNull Identifier id) {
        Optional<T> v = get(id);
        if (!v.isPresent()) throw new NoSuchElementException("Missing registry entry: " + registryId() + "/" + id);
        return v.get();
    }

    /** Все известные id (snapshot). */
    @NotNull Set<Identifier> ids();

    /** Все известные значения (snapshot). */
    @NotNull Collection<T> values();

    default int size() { return ids().size(); }
}
