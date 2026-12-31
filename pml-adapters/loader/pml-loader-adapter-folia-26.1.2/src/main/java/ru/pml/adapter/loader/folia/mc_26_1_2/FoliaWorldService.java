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
import java.util.Collections;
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
        try {
            List<Identifier> out = new ArrayList<Identifier>();
            for (World w : Bukkit.getWorlds()) out.add(Identifier.of(w.getName()));
            return out;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    @Override
    public @NotNull Optional<Identifier> defaultWorld() {
        try {
            List<World> worlds = Bukkit.getWorlds();
            if (worlds == null || worlds.isEmpty()) return Optional.empty();
            return Optional.of(Identifier.of(worlds.get(0).getName()));
        } catch (Throwable t) {
            return super.defaultWorld();
        }
    }

    @Override
    public @NotNull Optional<Position> spawn(@NotNull Identifier world) {
        World w = resolve(world);
        if (w == null) return Optional.empty();
        try {
            Location l = w.getSpawnLocation();
            return Optional.of(new Position(world, l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public boolean teleport(@NotNull PlayerAudience player, @NotNull Position position) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        try {
            Player p = Bukkit.getPlayer(player.uniqueId());
            if (p == null) return false;
            World w = resolve(position.world());
            if (w == null) return false;
            Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
            p.teleportAsync(loc);
            return true;
        } catch (Throwable t) {
            return false;
        }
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
        try {
            Block b = w.getBlockAt((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
            return Optional.of(Identifier.of(b.getType().getKey().toString()));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public boolean setBlock(@NotNull Position position, @NotNull Identifier blockId) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(blockId, "blockId");
        World w = resolve(position.world());
        if (w == null) return false;
        try {
            Material mat = Material.matchMaterial(blockId.toString());
            if (mat == null) mat = Material.matchMaterial("minecraft:" + blockId.path());
            if (mat == null || !mat.isBlock()) return false;
            Block b = w.getBlockAt((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
            b.setType(mat, false);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public long time(@NotNull Identifier world) {
        World w = resolve(world);
        if (w == null) return 0L;
        try { return w.getTime(); } catch (Throwable t) { return 0L; }
    }

    @Override
    public void time(@NotNull Identifier world, long value) {
        World w = resolve(world);
        if (w == null) return;
        try { w.setTime(value); } catch (Throwable ignored) {}
    }

    @Override
    public boolean dropItem(@NotNull Position position, @NotNull ru.pml.api.inventory.v1.ItemStack stack) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(stack, "stack");
        World w = resolve(position.world());
        if (w == null) return false;
        try {
            org.bukkit.inventory.ItemStack it = FoliaInventoryService.toNative(stack);
            if (it == null) return false;
            Location loc = new Location(w, position.x(), position.y(), position.z());
            w.dropItemNaturally(loc, it);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public @NotNull ru.pml.api.world.v1.WeatherType weather(@NotNull Identifier world) {
        World w = resolve(world);
        if (w == null) return ru.pml.api.world.v1.WeatherType.CLEAR;
        try {
            if (w.hasStorm() && w.isThundering()) return ru.pml.api.world.v1.WeatherType.THUNDER;
            if (w.hasStorm()) return ru.pml.api.world.v1.WeatherType.RAIN;
        } catch (Throwable ignored) {}
        return ru.pml.api.world.v1.WeatherType.CLEAR;
    }

    @Override
    public void weather(@NotNull Identifier world, @NotNull ru.pml.api.world.v1.WeatherType weather) {
        World w = resolve(world);
        if (w == null || weather == null) return;
        try {
            switch (weather) {
                case CLEAR:
                    w.setStorm(false); w.setThundering(false); break;
                case RAIN:
                    w.setStorm(true); w.setThundering(false); break;
                case THUNDER:
                    w.setStorm(true); w.setThundering(true); break;
            }
        } catch (Throwable ignored) {}
    }

    private static World resolve(Identifier world) {
        if (world == null) return null;
        World w = Bukkit.getWorld(world.toString());
        if (w == null) w = Bukkit.getWorld(world.path());
        return w;
    }
}
