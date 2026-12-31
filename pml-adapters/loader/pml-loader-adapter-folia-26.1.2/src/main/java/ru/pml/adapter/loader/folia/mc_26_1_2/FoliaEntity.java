package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.Position;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

class FoliaEntity implements ru.pml.api.entity.v1.Entity {
    protected final Plugin plugin;
    protected final Entity entity;

    FoliaEntity(Plugin plugin, Entity entity) { this.plugin = plugin; this.entity = Objects.requireNonNull(entity, "entity"); }

    static ru.pml.api.entity.v1.Entity wrap(Plugin plugin, Entity entity) {
        if (entity instanceof org.bukkit.entity.Player) return null;
        if (entity instanceof org.bukkit.entity.LivingEntity) return new FoliaLivingEntity(plugin, (org.bukkit.entity.LivingEntity) entity);
        return new FoliaEntity(plugin, entity);
    }

    protected void runOnEntity(Runnable r) {
        try { entity.getScheduler().execute(plugin, r, null, 0L); return; } catch (Throwable ignored) {}
        try { Bukkit.getScheduler().runTask(plugin, r); } catch (Throwable t) { try { r.run(); } catch (Throwable ignored2) {} }
    }

    @Override public @NotNull UUID uniqueId() { return entity.getUniqueId(); }
    @Override public @NotNull String name() { try { return entity.getName(); } catch (Throwable t) { return typeId().toString(); } }

    @Override
    public @NotNull Identifier typeId() {
        try { return Identifier.of(entity.getType().getKey().toString()); }
        catch (Throwable t) { return Identifier.mc("unknown"); }
    }

    @Override
    public @NotNull Optional<Position> position() {
        try {
            Location l = entity.getLocation();
            World w = l.getWorld();
            if (w == null) return Optional.empty();
            return Optional.of(new Position(Identifier.of(w.getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        } catch (Throwable t) { return Optional.empty(); }
    }

    @Override
    public @NotNull Optional<Identifier> worldId() {
        try { World w = entity.getWorld(); return w == null ? Optional.empty() : Optional.of(Identifier.of(w.getName())); }
        catch (Throwable t) { return Optional.empty(); }
    }

    @Override
    public boolean teleport(@NotNull Position position) {
        try {
            Objects.requireNonNull(position, "position");
            World w = org.bukkit.Bukkit.getWorld(position.world().toString());
            if (w == null) w = org.bukkit.Bukkit.getWorld(position.world().path());
            if (w == null) return false;
            Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
            entity.teleportAsync(loc);
            return true;
        } catch (Throwable t) { return false; }
    }

    @Override public boolean isValid() { try { return entity.isValid(); } catch (Throwable t) { return false; } }
    @Override public void remove() { runOnEntity(() -> { try { entity.remove(); } catch (Throwable ignored) {} }); }
    @Override public @NotNull Object handle() { return entity; }
}
