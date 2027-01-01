package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.core.world.v1.AbstractWorldService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class FoliaWorldService extends AbstractWorldService {
    private final FoliaSchedulerService scheduler;

    FoliaWorldService(FoliaSchedulerService scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public @NotNull Collection<Identifier> worlds() {
        List<Identifier> out = new ArrayList<Identifier>();
        for (World w : Bukkit.getWorlds()) out.add(Identifier.of(w.getName()));
        return out;
    }

    @Override
    public @NotNull Optional<Identifier> defaultWorld() {
        List<World> worlds = Bukkit.getWorlds();
        return worlds.isEmpty() ? Optional.empty() : Optional.of(Identifier.of(worlds.get(0).getName()));
    }

    @Override
    public @NotNull Optional<Position> spawn(@NotNull Identifier world) {
        World w = resolve(world);
        if (w == null) return Optional.empty();
        Location l = w.getSpawnLocation();
        return Optional.of(new Position(world, l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
    }

    @Override
    public boolean teleport(@NotNull PlayerAudience player, @NotNull Position position) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        Player p = Bukkit.getPlayer(player.uniqueId());
        if (p == null) return false;
        World w = resolve(position.world());
        if (w == null) return false;
        Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
        p.teleportAsync(loc);
        return true;
    }

    @Override
    public void runAt(@NotNull Position position, @NotNull Runnable task) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(task, "task");
        World w = resolve(position.world());
        if (w != null) {
            scheduler.runAt(w, (int) Math.floor(position.x()), (int) Math.floor(position.z()), task);
            return;
        }
        scheduler.runGlobal(task);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        World w = resolve(position.world());
        if (w == null) return scheduler.isMainThread();
        return scheduler.isOwnedByCurrentRegion(w, (int) Math.floor(position.x()), (int) Math.floor(position.z()));
    }

    @Override
    public @NotNull Optional<Identifier> blockIdAt(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        World w = resolve(position.world());
        if (w == null) return Optional.empty();
        Block b = w.getBlockAt((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
        return Optional.of(Identifier.of(b.getType().getKey().toString()));
    }

    @Override
    public boolean setBlock(@NotNull Position position, @NotNull Identifier blockId) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(blockId, "blockId");
        World w = resolve(position.world());
        if (w == null) return false;
        Material mat = Material.matchMaterial(blockId.toString());
        if (mat == null && Identifier.MINECRAFT.equals(blockId.namespace())) {
            mat = Material.matchMaterial("minecraft:" + blockId.path());
        }
        if (mat == null || !mat.isBlock()) return false;
        Block b = w.getBlockAt((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
        b.setType(mat, false);
        return true;
    }

    @Override
    public long time(@NotNull Identifier world) {
        World w = resolve(world);
        return w == null ? 0L : w.getTime();
    }

    @Override
    public void time(@NotNull Identifier world, long value) {
        // Folia требует изменение времени в глобальном потоке сервера.
        // World объект получаем внутри задачи, чтобы не передавать ссылку между регионами.
        scheduler.runGlobal(() -> {
            World w = resolve(world);
            if (w != null) w.setTime(value);
        });
    }

    @Override
    public boolean dropItem(@NotNull Position position, @NotNull ru.pml.api.inventory.v1.ItemStack stack) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(stack, "stack");
        World w = resolve(position.world());
        if (w == null) return false;
        org.bukkit.inventory.ItemStack it = FoliaInventoryService.toNative(stack);
        if (it == null) return false;
        Location loc = new Location(w, position.x(), position.y(), position.z());
        scheduler.runAt(w, loc.getBlockX(), loc.getBlockZ(), () -> w.dropItemNaturally(loc, it));
        return true;
    }

    @Override
    public @NotNull ru.pml.api.world.v1.WeatherType weather(@NotNull Identifier world) {
        World w = resolve(world);
        if (w == null) return ru.pml.api.world.v1.WeatherType.CLEAR;
        if (w.hasStorm() && w.isThundering()) return ru.pml.api.world.v1.WeatherType.THUNDER;
        if (w.hasStorm()) return ru.pml.api.world.v1.WeatherType.RAIN;
        return ru.pml.api.world.v1.WeatherType.CLEAR;
    }

    @Override
    public void weather(@NotNull Identifier world, @NotNull ru.pml.api.world.v1.WeatherType weather) {
        if (weather == null) return;
        // Folia требует изменение погоды в глобальном потоке сервера.
        scheduler.runGlobal(() -> {
            World w = resolve(world);
            if (w == null) return;
            switch (weather) {
                case CLEAR:
                    w.setStorm(false); w.setThundering(false); break;
                case RAIN:
                    w.setStorm(true); w.setThundering(false); break;
                case THUNDER:
                    w.setStorm(true); w.setThundering(true); break;
            }
        });
    }

    private static World resolve(Identifier world) {
        if (world == null) return null;
        World w = Bukkit.getWorld(world.toString());
        if (w == null && Identifier.MINECRAFT.equals(world.namespace())) {
            w = Bukkit.getWorld(world.path());
        }
        return w;
    }
}
