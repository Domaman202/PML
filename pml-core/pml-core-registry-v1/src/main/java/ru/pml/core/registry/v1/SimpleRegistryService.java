package ru.pml.core.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.registry.v1.Registrar;
import ru.pml.api.registry.v1.RegistryEntry;
import ru.pml.api.registry.v1.RegistryService;
import ru.pml.api.registry.v1.RegistryView;
import ru.pml.api.registry.v1.ResourceKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** Простая in-memory реализация {@link RegistryService} (для тестов/общего кода). */
public final class SimpleRegistryService implements RegistryService {
    private final ConcurrentHashMap<Identifier, SimpleRegistry<?>> registries = new ConcurrentHashMap<Identifier, SimpleRegistry<?>>();

    @Override
    @SuppressWarnings("unchecked")
    public <T> @NotNull Optional<Registrar<T>> registrar(@NotNull Identifier registryId) {
        if (registryId == null) return Optional.empty();
        return Optional.<Registrar<T>>of((Registrar<T>) registries.computeIfAbsent(registryId, SimpleRegistry::new));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> @NotNull Optional<RegistryView<T>> registry(@NotNull Identifier registryId) {
        if (registryId == null) return Optional.empty();
        SimpleRegistry<?> r = registries.get(registryId);
        return r == null ? Optional.<RegistryView<T>>empty() : Optional.<RegistryView<T>>of((RegistryView<T>) r);
    }

    @Override
    public @NotNull Collection<Identifier> registries() {
        return Collections.unmodifiableList(new ArrayList<Identifier>(new LinkedHashSet<Identifier>(registries.keySet())));
    }

    /** Замораживает реестр (запрещает дальнейшую регистрацию). */
    public void freeze(@NotNull Identifier registryId) {
        SimpleRegistry<?> r = registries.get(registryId);
        if (r != null) r.frozen = true;
    }

    public boolean isFrozen(@NotNull Identifier registryId) {
        SimpleRegistry<?> r = registries.get(registryId);
        return r != null && r.frozen;
    }

    private static final class SimpleRegistry<T> implements Registrar<T>, RegistryView<T> {
        private final Identifier registryId;
        private final Map<Identifier, RegistryEntry<T>> entries = Collections.synchronizedMap(new LinkedHashMap<Identifier, RegistryEntry<T>>());
        private volatile boolean frozen = false;

        SimpleRegistry(Identifier registryId) { this.registryId = registryId; }

        @Override public @NotNull Identifier registryId() { return registryId; }
        @Override public boolean isFrozen() { return frozen; }

        @Override
        public @NotNull RegistryEntry<T> register(@NotNull Identifier id, @NotNull Supplier<? extends T> supplier) {
            if (id == null) throw new IllegalArgumentException("id must not be null");
            if (supplier == null) throw new IllegalArgumentException("supplier must not be null");
            if (frozen) throw new IllegalStateException("Registry is frozen: " + registryId);
            ResourceKey<T> key = ResourceKey.of(registryId, id);
            RegistryEntry<T> entry = new SimpleRegistryEntry<T>(key, supplier);
            synchronized (entries) {
                if (frozen) throw new IllegalStateException("Registry is frozen: " + registryId);
                if (entries.containsKey(id)) throw new IllegalArgumentException("Duplicate registry entry: " + key);
                entries.put(id, entry);
            }
            return entry;
        }

        @Override
        public @NotNull Optional<T> get(@NotNull Identifier id) {
            if (id == null) return Optional.empty();
            RegistryEntry<T> e;
            synchronized (entries) { e = entries.get(id); }
            return e == null ? Optional.<T>empty() : Optional.of(e.get());
        }

        @Override
        public @NotNull Set<Identifier> ids() {
            synchronized (entries) { return new LinkedHashSet<Identifier>(entries.keySet()); }
        }

        @Override
        public @NotNull Collection<T> values() {
            synchronized (entries) {
                List<T> out = new ArrayList<T>(entries.size());
                for (RegistryEntry<T> e : entries.values()) out.add(e.get());
                return Collections.unmodifiableList(out);
            }
        }
    }
}
