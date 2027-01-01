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

class FoliaEntity implements ru.pml.api.entity.v1.Entity {
    protected final Entity entity;

    FoliaEntity(Entity entity) { this.entity = Objects.requireNonNull(entity, "entity"); }

    static ru.pml.api.entity.v1.Entity wrap(Entity entity) {
        if (entity instanceof org.bukkit.entity.Player) return null;
        if (entity instanceof org.bukkit.entity.LivingEntity) return new FoliaLivingEntity((org.bukkit.entity.LivingEntity) entity);
        return new FoliaEntity(entity);
    }

    protected void runOnEntity(Runnable r) {
        // Paper/Folia: entity scheduler отсутствует на не-Folia серверах (LinkageError).
        try { entity.getScheduler().execute(FoliaPmlLoaderAdapter.plugin(), r, null, 0L); return; }
        catch (LinkageError | IllegalStateException | UnsupportedOperationException ignored) {}
        try { Bukkit.getScheduler().runTask(FoliaPmlLoaderAdapter.plugin(), r); }
        catch (IllegalStateException | UnsupportedOperationException t) { r.run(); }
    }

    @Override public @NotNull UUID uniqueId() { return entity.getUniqueId(); }
    @Override public @NotNull String name() { return entity.getName(); }

    @Override
    public @NotNull Identifier typeId() {
        return Identifier.of(entity.getType().getKey().toString());
    }

    @Override
    public @NotNull Optional<Position> position() {
        // Folia выбрасывает IllegalStateException при обращении к сущности вне её региона.
        try {
            Location l = entity.getLocation();
            World w = l.getWorld();
            if (w == null) return Optional.empty();
            return Optional.of(new Position(Identifier.of(w.getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        } catch (IllegalStateException t) { return Optional.empty(); }
    }

    @Override
    public @NotNull Optional<Identifier> worldId() {
        try { World w = entity.getWorld(); return w == null ? Optional.empty() : Optional.of(Identifier.of(w.getName())); }
        catch (IllegalStateException t) { return Optional.empty(); }
    }

    @Override
    public boolean teleport(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        // Некорректные ID/позиция или вызов вне региона: IllegalArgumentException / IllegalStateException.
        try {
            World w = Bukkit.getWorld(position.world().toString());
            if (w == null) w = Bukkit.getWorld(position.world().path());
            if (w == null) return false;
            Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
            entity.teleportAsync(loc);
            return true;
        } catch (IllegalArgumentException | IllegalStateException | LinkageError t) { return false; }
    }

    @Override public boolean isValid() { return entity.isValid(); }
    @Override public void remove() { runOnEntity(() -> {
        try { entity.remove(); } catch (IllegalStateException ignored) {}
    }); }
    @Override public @NotNull Object handle() { return entity; }
}
