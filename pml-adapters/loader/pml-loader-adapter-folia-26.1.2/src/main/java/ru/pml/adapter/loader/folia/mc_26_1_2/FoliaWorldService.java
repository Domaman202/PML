package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.api.world.v1.WorldService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Реализация {@link ru.pml.api.world.v1.WorldService} для Folia/Paper. */
final class FoliaWorldService implements WorldService {
    private final Scheduler scheduler;

    FoliaWorldService(@NotNull Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public @NotNull Collection<Identifier> worlds() {
        List<Identifier> out = new ArrayList<Identifier>();
        for (World w : Bukkit.getWorlds()) out.add(Identifier.of(w.getName()));
        return Collections.unmodifiableList(out);
    }

    @Override
    public @NotNull Optional<Identifier> defaultWorld() {
        List<World> worlds = Bukkit.getWorlds();
        if (worlds.isEmpty()) return Optional.empty();
        return Optional.of(Identifier.of(worlds.get(0).getName()));
    }

    @Override
    public boolean isLoaded(@NotNull Identifier world) {
        return resolve(world) != null;
    }

    @Override
    public @NotNull Optional<Position> spawn(@NotNull Identifier world) {
        World w = resolve(world);
        if (w == null) return Optional.empty();
        Location s = w.getSpawnLocation();
        return Optional.of(new Position(Identifier.of(w.getName()), s.getX(), s.getY(), s.getZ(), s.getYaw(), s.getPitch()));
    }

    @Override
    public boolean teleport(@NotNull PlayerAudience player, @NotNull Position position) {
        return player.teleport(position);
    }

    @Override
    public void runAt(@NotNull Position position, @NotNull Runnable task) {
        World w = resolve(position.world());
        if (w != null) {
            scheduler.runAt(w, (int) Math.floor(position.x()), (int) Math.floor(position.z()), task);
            return;
        }
        scheduler.runGlobal(task);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Position position) {
        World w = resolve(position.world());
        if (w == null) return false;
        return scheduler.isOwnedByCurrentRegion(w, (int) Math.floor(position.x()), (int) Math.floor(position.z()));
    }

    private static World resolve(Identifier world) {
        if (world == null) return null;
        World w = Bukkit.getWorld(world.toString());
        if (w == null) w = Bukkit.getWorld(world.path());
        return w;
    }
}