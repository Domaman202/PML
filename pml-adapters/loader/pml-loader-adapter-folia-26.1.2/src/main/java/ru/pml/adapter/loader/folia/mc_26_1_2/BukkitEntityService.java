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

/** Базовая реализация EntityService для Bukkit/Paper (без Folia-only API). */
class BukkitEntityService extends AbstractEntityService {
    @Override
    public @NotNull Collection<? extends ru.pml.api.entity.v1.Player> onlinePlayers() {
        List<ru.pml.api.entity.v1.Player> out = new ArrayList<ru.pml.api.entity.v1.Player>();
        for (Player p : Bukkit.getOnlinePlayers()) out.add(BukkitPlayer.wrap(p));
        return out;
    }

    @Override
    public @NotNull Optional<Entity> spawn(@NotNull ru.pml.api.base.Identifier entityType, @NotNull ru.pml.api.server.v1.Position position) {
        if (entityType == null || position == null) return Optional.empty();
        org.bukkit.World w = Bukkit.getWorld(position.world().toString());
        if (w == null) w = Bukkit.getWorld(position.world().path());
        if (w == null) return Optional.empty();
        org.bukkit.entity.EntityType type = org.bukkit.Registry.ENTITY_TYPE.get(org.bukkit.NamespacedKey.fromString(entityType.toString()));
        if (type == null) {
            type = org.bukkit.entity.EntityType.valueOf(entityType.path().toUpperCase(java.util.Locale.ROOT));
        }
        if (type == null) return Optional.empty();
        org.bukkit.Location loc = new org.bukkit.Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
        org.bukkit.entity.Entity e = w.spawnEntity(loc, type);
        if (e == null) return Optional.empty();
        ru.pml.api.entity.v1.Entity wrapped = BukkitEntity.wrap(e);
        return Optional.ofNullable(wrapped != null ? wrapped : new BukkitEntity(e));
    }

    @Override
    public @NotNull Optional<Entity> entity(@NotNull UUID uuid) {
        Optional<ru.pml.api.entity.v1.Player> p = player(uuid);
        if (p.isPresent()) return Optional.<Entity>of(p.get());
        org.bukkit.entity.Entity e = Bukkit.getEntity(uuid);
        if (e != null) {
            ru.pml.api.entity.v1.Entity wrapped = BukkitEntity.wrap(e);
            if (wrapped != null) return Optional.of(wrapped);
        }
        return Optional.empty();
    }
}