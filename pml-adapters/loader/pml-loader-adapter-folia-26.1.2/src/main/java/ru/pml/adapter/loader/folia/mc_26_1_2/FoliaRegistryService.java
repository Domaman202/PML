package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Keyed;
import org.bukkit.Material;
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
import java.util.Locale;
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
        if (registryId != null && Identifier.MINECRAFT.equals(registryId.namespace())) {
            String p = registryId.path();
            if ("item".equals(p)) return Optional.<RegistryView<T>>of((RegistryView<T>) new MaterialRegistryView(registryId, true, false));
            if ("block".equals(p)) return Optional.<RegistryView<T>>of((RegistryView<T>) new MaterialRegistryView(registryId, false, true));
        }
        Registry<?> bukkit = resolveBukkit(registryId);
        if (bukkit != null) return Optional.<RegistryView<T>>of((RegistryView<T>) new BukkitRegistryView(registryId, bukkit));
        return fallback.registry(registryId);
    }

    @Override
    public @NotNull Collection<Identifier> registries() {
        LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
        // Not exhaustive; include known Bukkit registries we can resolve.
        out.add(Identifier.mc("item"));
        out.add(Identifier.mc("block"));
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
        if (registryId == null || !Identifier.MINECRAFT.equals(registryId.namespace())) return null;
        String p = registryId.path();
        if ("enchantment".equals(p)) return Registry.ENCHANTMENT;
        if ("mob_effect".equals(p) || "potion_effect_type".equals(p)) return Registry.EFFECT;
        if ("entity_type".equals(p)) return Registry.ENTITY_TYPE;
        if ("sound_event".equals(p)) return Registry.SOUNDS;
        if ("potion".equals(p)) return Registry.POTION;
        if ("particle_type".equals(p)) return Registry.PARTICLE_TYPE;
        if ("biome".equals(p)) return Registry.BIOME;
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
            // Некорректный NamespacedKey из пользовательского ввода возвращает null / бросает IllegalArgumentException.
            try {
                NamespacedKey key = NamespacedKey.fromString(id.toString());
                if (key == null) return Optional.empty();
                Object v = registry.get(key);
                return v == null ? Optional.empty() : Optional.of(v);
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }

        @Override
        public @NotNull Set<Identifier> ids() {
            LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
            for (Object o : registry) {
                if (o instanceof Keyed) {
                    NamespacedKey k = ((Keyed) o).getKey();
                    out.add(Identifier.of(k.getNamespace(), k.getKey()));
                }
            }
            return out;
        }

        @Override
        public @NotNull Collection<Object> values() {
            List<Object> out = new ArrayList<Object>();
            for (Object v : registry) out.add(v);
            return Collections.unmodifiableList(out);
        }
    }

    /** Material-backed view for item/block id suggestions on Paper/Folia. */
    private static final class MaterialRegistryView implements RegistryView<Material> {
        private final Identifier registryId;
        private final boolean items;
        private final boolean blocks;
        MaterialRegistryView(Identifier registryId, boolean items, boolean blocks) {
            this.registryId = registryId;
            this.items = items;
            this.blocks = blocks;
        }

        @Override public @NotNull Identifier registryId() { return registryId; }

        @Override
        public @NotNull Optional<Material> get(@NotNull Identifier id) {
            if (id == null) return Optional.empty();
            try {
                Material m = Material.matchMaterial(id.toString());
                if (m == null && Identifier.MINECRAFT.equals(id.namespace())) {
                    m = Material.matchMaterial("minecraft:" + id.path());
                }
                return (m == null || !matches(m)) ? Optional.empty() : Optional.of(m);
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }

        @Override
        public @NotNull Set<Identifier> ids() {
            LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
            for (Material m : Material.values()) {
                if (matches(m)) out.add(Identifier.mc(m.name().toLowerCase(Locale.ROOT)));
            }
            return out;
        }

        @Override
        public @NotNull Collection<Material> values() {
            List<Material> out = new ArrayList<Material>();
            for (Material m : Material.values()) {
                if (matches(m)) out.add(m);
            }
            return Collections.unmodifiableList(out);
        }

        @SuppressWarnings("deprecation")
        private boolean matches(Material m) {
            if (m.isLegacy()) return false;
            return items ? m.isItem() : blocks && m.isBlock();
        }
    }
}
