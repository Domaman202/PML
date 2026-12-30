package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.registry.v1.Registrar;
import ru.pml.api.registry.v1.RegistryService;
import ru.pml.api.registry.v1.RegistryView;
import ru.pml.core.registry.v1.SimpleRegistryService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Folia/Paper RegistryService: read-only views over Bukkit registries where possible + in-memory fallback. */
final class FoliaRegistryService implements RegistryService {
    private final SimpleRegistryService fallback = new SimpleRegistryService();

    @Override
    public <T> @NotNull Optional<Registrar<T>> registrar(@NotNull Identifier registryId) {
        // Paper/Folia plugin runtime does not support registering custom MC content registries.
        // Provide in-memory registrar for PML-level keys.
        return fallback.registrar(registryId);
    }

    @Override
    @SuppressWarnings({"unchecked","rawtypes"})
    public <T> @NotNull Optional<RegistryView<T>> registry(@NotNull Identifier registryId) {
        Registry<?> bukkit = resolveBukkit(registryId);
        if (bukkit != null) return Optional.<RegistryView<T>>of((RegistryView<T>) new BukkitRegistryView(registryId, bukkit));
        return fallback.registry(registryId);
    }

    @Override
    public @NotNull Collection<Identifier> registries() {
        LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
        // Not exhaustive; include known Bukkit registries we can resolve.
        out.add(Identifier.mc("enchantment"));
        out.add(Identifier.mc("mob_effect"));
        out.add(Identifier.mc("entity_type"));
        out.add(Identifier.mc("sound_event"));
        out.add(Identifier.mc("potion"));
        out.add(Identifier.mc("particle_type"));
        out.add(Identifier.mc("biome"));
        out.addAll(fallback.registries());
        return Collections.unmodifiableList(new ArrayList<Identifier>(out));
    }

    private static Registry<?> resolveBukkit(Identifier registryId) {
        if (registryId == null) return null;
        String p = registryId.path();
        try {
            if ("enchantment".equals(p)) return Registry.ENCHANTMENT;
            if ("mob_effect".equals(p) || "potion_effect_type".equals(p)) return Registry.EFFECT;
            if ("entity_type".equals(p)) return Registry.ENTITY_TYPE;
            if ("sound_event".equals(p)) return Registry.SOUNDS;
            if ("potion".equals(p)) return Registry.POTION;
            if ("particle_type".equals(p)) return Registry.PARTICLE_TYPE;
            if ("biome".equals(p)) return Registry.BIOME;
        } catch (Throwable ignored) {}
        return null;
    }

    @SuppressWarnings({"rawtypes"})
    private static final class BukkitRegistryView implements RegistryView<Object> {
        private final Identifier registryId;
        private final Registry registry;
        BukkitRegistryView(Identifier registryId, Registry registry) { this.registryId = registryId; this.registry = registry; }

        @Override public @NotNull Identifier registryId() { return registryId; }

        @Override
        public @NotNull Optional<Object> get(@NotNull Identifier id) {
            if (id == null) return Optional.empty();
            try {
                NamespacedKey key = NamespacedKey.fromString(id.toString());
                if (key == null) return Optional.empty();
                Object v = registry.get(key);
                if (v == null) return Optional.empty();
                return Optional.of(v);
            } catch (Throwable t) {
                return Optional.empty();
            }
        }

        @Override
        public @NotNull Set<Identifier> ids() {
            LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
            try {
                for (Object o : registry) {
                    if (o instanceof Keyed) {
                        NamespacedKey k = ((Keyed) o).getKey();
                        out.add(Identifier.of(k.getNamespace(), k.getKey()));
                    }
                }
            } catch (Throwable ignored) {}
            return out;
        }

        @Override
        public @NotNull Collection<Object> values() {
            List<Object> out = new ArrayList<Object>();
            try { for (Object v : registry) out.add(v); } catch (Throwable ignored) {}
            return Collections.unmodifiableList(out);
        }
    }
}
