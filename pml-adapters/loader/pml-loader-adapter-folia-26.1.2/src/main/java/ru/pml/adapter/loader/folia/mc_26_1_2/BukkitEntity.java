package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.Position;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Базовая реализация сущности для Bukkit/Paper (без Folia-only API). */
class BukkitEntity implements ru.pml.api.entity.v1.Entity {
    protected final Entity entity;

    BukkitEntity(Entity entity) { this.entity = Objects.requireNonNull(entity, "entity"); }

    static ru.pml.api.entity.v1.Entity wrap(Entity entity) {
        if (entity instanceof org.bukkit.entity.Player) return null;
        if (entity instanceof org.bukkit.entity.LivingEntity) return BukkitLivingEntity.wrap((org.bukkit.entity.LivingEntity) entity);
        return new BukkitEntity(entity);
    }

    protected void runOnEntity(Runnable r) {
        // Bukkit scheduler (works on Paper and non-Folia servers).
        Bukkit.getScheduler().runTask(FoliaPmlLoaderAdapter.plugin(), r);
    }

    @Override public @NotNull UUID uniqueId() { return entity.getUniqueId(); }
    @Override public @NotNull String name() { return entity.getName(); }

    @Override
    public @NotNull Identifier typeId() {
        return Identifier.of(entity.getType().getKey().toString());
    }

    @Override
    public @NotNull Optional<Position> position() {
        Location l = entity.getLocation();
        World w = l.getWorld();
        if (w == null) return Optional.empty();
        return Optional.of(new Position(Identifier.of(w.getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
    }

    @Override
    public @NotNull Optional<Identifier> worldId() {
        World w = entity.getWorld();
        return w == null ? Optional.empty() : Optional.of(Identifier.of(w.getName()));
    }

    @Override
    public boolean teleport(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        World w = Bukkit.getWorld(position.world().toString());
        if (w == null) w = Bukkit.getWorld(position.world().path());
        if (w == null) return false;
        Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
        entity.teleport(loc);
        return true;
    }

    @Override public boolean isValid() { return entity.isValid(); }
    @Override public void remove() { runOnEntity(() -> entity.remove()); }
    @Override public @NotNull Object handle() { return entity; }
}