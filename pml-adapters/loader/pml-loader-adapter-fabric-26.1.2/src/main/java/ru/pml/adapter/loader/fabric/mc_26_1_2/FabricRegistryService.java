package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.registry.v1.Registrar;
import ru.pml.api.registry.v1.RegistryEntry;
import ru.pml.api.registry.v1.RegistryService;
import ru.pml.api.registry.v1.RegistryView;
import ru.pml.api.registry.v1.ResourceKey;
import ru.pml.core.registry.v1.SimpleRegistryService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** Fabric-backed RegistryService: native MC registry views + registration where supported, fallback to in-memory. */
final class FabricRegistryService implements RegistryService {
    private final SimpleRegistryService fallback = new SimpleRegistryService();

    @Override
    @SuppressWarnings({"unchecked","rawtypes"})
    public <T> @NotNull Optional<Registrar<T>> registrar(@NotNull Identifier registryId) {
        Registry<?> mc = resolve(registryId);
        if (mc != null) return Optional.<Registrar<T>>of(new McRegistrar(registryId, mc));
        return fallback.registrar(registryId);
    }

    @Override
    @SuppressWarnings({"unchecked","rawtypes"})
    public <T> @NotNull Optional<RegistryView<T>> registry(@NotNull Identifier registryId) {
        Registry<?> mc = resolve(registryId);
        if (mc != null) return Optional.<RegistryView<T>>of(new McRegistryView(registryId, mc));
        return fallback.registry(registryId);
    }

    @Override
    public @NotNull Collection<Identifier> registries() {
        LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
        try {
            for (Object o : BuiltInRegistries.REGISTRY.keySet()) {
                out.add(FabricIdentifiers.fromMinecraft((net.minecraft.resources.Identifier) o));
            }
        } catch (Throwable ignored) {}
        out.addAll(fallback.registries());
        return Collections.unmodifiableList(new ArrayList<Identifier>(out));
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private static Registry<?> resolve(Identifier registryId) {
        if (registryId == null) return null;
        try {
            net.minecraft.resources.Identifier mcId = FabricIdentifiers.toMinecraft(registryId);
            Object reg = BuiltInRegistries.REGISTRY.getValue(mcId);
            if (reg instanceof Registry) return (Registry<?>) reg;
        } catch (Throwable ignored) {}
        // Common aliases / fallback by path for convenience
        try {
            String path = registryId.path();
            if ("item".equals(path)) return BuiltInRegistries.ITEM;
            if ("block".equals(path)) return BuiltInRegistries.BLOCK;
            if ("block_entity_type".equals(path)) return BuiltInRegistries.BLOCK_ENTITY_TYPE;
            if ("entity_type".equals(path)) return BuiltInRegistries.ENTITY_TYPE;
            if ("menu".equals(path)) return BuiltInRegistries.MENU;
            if ("sound_event".equals(path)) return BuiltInRegistries.SOUND_EVENT;
            if ("recipe_serializer".equals(path)) return BuiltInRegistries.RECIPE_SERIALIZER;
            if ("recipe_type".equals(path)) return BuiltInRegistries.RECIPE_TYPE;
        } catch (Throwable ignored) {}
        return null;
    }

    private static final class McRegistryView<T> implements RegistryView<T> {
        private final Identifier registryId;
        private final Registry<T> registry;
        McRegistryView(Identifier registryId, Registry<T> registry) { this.registryId = registryId; this.registry = registry; }

        @Override public @NotNull Identifier registryId() { return registryId; }

        @Override
        public @NotNull Optional<T> get(@NotNull Identifier id) {
            if (id == null) return Optional.empty();
            try {
                T v = registry.getValue(FabricIdentifiers.toMinecraft(id));
                return v == null ? Optional.<T>empty() : Optional.of(v);
            } catch (Throwable t) {
                return Optional.empty();
            }
        }

        @Override
        public @NotNull Set<Identifier> ids() {
            LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
            try {
                for (net.minecraft.resources.Identifier id : registry.keySet()) out.add(FabricIdentifiers.fromMinecraft(id));
            } catch (Throwable ignored) {}
            return out;
        }

        @Override
        public @NotNull Collection<T> values() {
            List<T> out = new ArrayList<T>();
            try {
                for (T v : registry) out.add(v);
            } catch (Throwable ignored) {}
            return Collections.unmodifiableList(out);
        }
    }

    private static final class McRegistrar<T> implements Registrar<T> {
        private final Identifier registryId;
        private final Registry<T> registry;
        McRegistrar(Identifier registryId, Registry<T> registry) { this.registryId = registryId; this.registry = registry; }

        @Override public @NotNull Identifier registryId() { return registryId; }

        @Override
        public @NotNull RegistryEntry<T> register(@NotNull Identifier id, @NotNull Supplier<? extends T> supplier) {
            if (id == null) throw new IllegalArgumentException("id must not be null");
            if (supplier == null) throw new IllegalArgumentException("supplier must not be null");
            final net.minecraft.resources.Identifier mcId = FabricIdentifiers.toMinecraft(id);
            try {
                if (registry.containsKey(mcId)) {
                    throw new IllegalArgumentException("Duplicate registry entry: " + registryId + "/" + id);
                }
            } catch (Throwable ignored) {}
            final T value;
            try {
                value = supplier.get();
            } catch (RuntimeException e) { throw e; }
            catch (Exception e) { throw new RuntimeException(e); }

            final T registered;
            try {
                registered = Registry.register(registry, mcId, value);
            } catch (RuntimeException e) {
                throw e;
            } catch (Throwable t) {
                throw new RuntimeException("Failed to register " + registryId + "/" + id, t);
            }
            final ResourceKey<T> key = ResourceKey.of(registryId, id);
            return new RegistryEntry<T>() {
                @Override public @NotNull ResourceKey<T> key() { return key; }
                @Override public @NotNull T get() { return registered; }
                @Override public @NotNull Optional<T> getOptional() { return Optional.of(registered); }
                @Override public boolean isBound() { return true; }
            };
        }
    }
}
