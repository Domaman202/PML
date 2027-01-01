package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.entity.v1.Entity;
import ru.pml.core.entity.v1.AbstractEntityService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Folia-специфичная реализация EntityService. Использует FoliaPlayer и FoliaEntity обёртки. */
class FoliaEntityService extends BukkitEntityService {
    @Override
    public @NotNull Collection<? extends ru.pml.api.entity.v1.Player> onlinePlayers() {
        List<ru.pml.api.entity.v1.Player> out = new ArrayList<ru.pml.api.entity.v1.Player>();
        for (Player p : Bukkit.getOnlinePlayers()) out.add(FoliaPlayer.wrap(p));
        return out;
    }

    @Override
    public @NotNull Optional<Entity> spawn(@NotNull ru.pml.api.base.Identifier entityType, @NotNull ru.pml.api.server.v1.Position position) {
        Optional<Entity> result = super.spawn(entityType, position);
        // Перезаписываем сущность с Folia-обёрткой вместо BukkitEntity
        if (result.isPresent()) {
            org.bukkit.entity.Entity e = Bukkit.getEntity(((ru.pml.api.entity.v1.Entity) result.get()).uniqueId());
            if (e != null && !(e instanceof Player)) {
                ru.pml.api.entity.v1.Entity wrapped = FoliaEntity.wrap(e);
                if (wrapped != null) return Optional.of(wrapped);
            }
        }
        return result;
    }

    @Override
    public @NotNull Optional<Entity> entity(@NotNull UUID uuid) {
        Optional<ru.pml.api.entity.v1.Player> p = player(uuid);
        if (p.isPresent()) return Optional.<Entity>of(p.get());
        org.bukkit.entity.Entity e = Bukkit.getEntity(uuid);
        if (e != null) {
            ru.pml.api.entity.v1.Entity wrapped = FoliaEntity.wrap(e);
            if (wrapped != null) return Optional.of(wrapped);
        }
        return Optional.empty();
    }
}