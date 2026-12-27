package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.MutableModRegistry;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Реестр, который наполняет {@link ModLoader} после решения зависимостей. */
public final class DefaultModRegistry implements MutableModRegistry {

    private final Map<String, ModContainer> mods;

    public DefaultModRegistry() {
        this.mods = new ConcurrentHashMap<String, ModContainer>();
    }

    /** {@inheritDoc} */
    @Override
    public void install(@NotNull Collection<ModContainer> found) {
        if (found == null) {
            throw new IllegalArgumentException("Found mods collection is required");
        }
        for (ModContainer container : found) {
            if (container == null) {
                throw new IllegalArgumentException("Mod container is required");
            }
            // Отсутствующие метаданные или id считаются ошибкой, а не NPE.
            String id = container.metadata() == null ? null : container.metadata().id();
            if (id == null) {
                throw new IllegalArgumentException("Mod metadata id is required");
            }
            if (mods.putIfAbsent(id, container) != null) {
                throw new IllegalArgumentException("duplicate mod id: " + id);
            }
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clear() {
        mods.clear();
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull Optional<ModContainer> find(@NotNull String id) {
        return Optional.ofNullable(mods.get(id));
    }

    /** {@inheritDoc} */
    @Override
    public boolean isLoaded(@NotNull String id) {
        return mods.containsKey(id);
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull String version(@NotNull String id) {
        ModContainer container = mods.get(id);
        return container == null ? "" : container.metadata().version();
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull Collection<ModContainer> all() {
        return Collections.unmodifiableCollection(mods.values());
    }
}
