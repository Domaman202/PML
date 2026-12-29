package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelData;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.api.world.v1.WorldService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Реализация {@link ru.pml.api.world.v1.WorldService} для Fabric. */
final class FabricWorldService implements WorldService {
    private final Supplier<MinecraftServer> server;
    private final Scheduler scheduler;

    FabricWorldService(Supplier<MinecraftServer> server, Scheduler scheduler) {
        this.server = server;
        this.scheduler = scheduler;
    }

    @Override
    public @NotNull Collection<String> worlds() {
        MinecraftServer srv = server.get();
        if (srv == null) return Collections.emptyList();
        List<String> out = new ArrayList<String>();
        for (ServerLevel level : srv.getAllLevels()) {
            out.add(String.valueOf(level.dimension().identifier()));
        }
        return Collections.unmodifiableList(out);
    }

    @Override
    public @NotNull Optional<String> defaultWorld() {
        MinecraftServer srv = server.get();
        if (srv == null) return Optional.empty();
        ServerLevel overworld = srv.overworld();
        if (overworld == null) return Optional.empty();
        return Optional.of(String.valueOf(overworld.dimension().identifier()));
    }

    @Override
    public boolean isLoaded(@NotNull String world) {
        return findLevel(world).isPresent();
    }

    @Override
    public @NotNull Optional<Position> spawn(@NotNull String world) {
        ServerLevel level = findLevel(world).orElse(null);
        if (level == null) return Optional.empty();
        try {
            LevelData.RespawnData respawn = level.getRespawnData();
            BlockPos pos = respawn.pos();
            return Optional.of(new Position(String.valueOf(level.dimension().identifier()), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, respawn.yaw(), respawn.pitch()));
        } catch (Throwable t) {
            return Optional.of(new Position(String.valueOf(level.dimension().identifier()), 0.5, 64.0, 0.5, 0f, 0f));
        }
    }

    @Override
    public boolean teleport(@NotNull PlayerAudience player, @NotNull Position position) {
        return player.teleport(position);
    }

    @Override
    public void runAt(@NotNull Position position, @NotNull Runnable task) {
        // Fabric has no region threading; main/global is fine.
        scheduler.runGlobal(task);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Position position) {
        return scheduler.isMainThread();
    }

    private Optional<ServerLevel> findLevel(String world) {
        MinecraftServer srv = server.get();
        if (srv == null || world == null) return Optional.empty();
        for (ServerLevel level : srv.getAllLevels()) {
            if (world.equals(String.valueOf(level.dimension().identifier()))) return Optional.of(level);
        }
        return Optional.empty();
    }
}
