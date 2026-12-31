package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import java.util.function.Supplier;

final class FabricWorldService extends AbstractWorldService {
    private final Supplier<MinecraftServer> server;
    private final FabricSchedulerService scheduler;

    FabricWorldService(Supplier<MinecraftServer> server, FabricSchedulerService scheduler) {
        this.server = server;
        this.scheduler = scheduler;
    }

    @Override
    public @NotNull Collection<Identifier> worlds() {
        MinecraftServer s = server.get();
        if (s == null) return Collections.emptyList();
        List<Identifier> out = new ArrayList<Identifier>();
        for (ServerLevel level : s.getAllLevels()) out.add(FabricIdentifiers.fromMinecraft(level.dimension().identifier()));
        return out;
    }

    @Override
    public @NotNull Optional<Identifier> defaultWorld() {
        MinecraftServer s = server.get();
        if (s == null) return Optional.empty();
        try { return Optional.of(FabricIdentifiers.fromMinecraft(s.overworld().dimension().identifier())); }
        catch (Throwable t) { return super.defaultWorld(); }
    }

    @Override
    public @NotNull Optional<Position> spawn(@NotNull Identifier world) {
        ServerLevel level = level(world);
        if (level == null) return Optional.empty();
        try {
            net.minecraft.core.BlockPos p = level.getRespawnData().pos();
            return Optional.of(new Position(world, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0f, 0f));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public boolean teleport(@NotNull PlayerAudience player, @NotNull Position position) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        MinecraftServer s = server.get();
        if (s == null) return false;
        ServerPlayer p = null;
        try { p = s.getPlayerList().getPlayer(player.uniqueId()); } catch (Throwable ignored) {}
        if (p == null) return false;
        return FabricPlayer.wrap(server, p).teleport(position);
    }

    @Override
    public void runAt(@NotNull Position position, @NotNull Runnable task) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(task, "task");
        // Fabric server is single-threaded; run on server thread.
        scheduler.runGlobal(task);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        return scheduler.isMainThread();
    }

    private ServerLevel level(Identifier world) {
        MinecraftServer s = server.get();
        if (s == null || world == null) return null;
        for (ServerLevel level : s.getAllLevels()) {
            if (FabricIdentifiers.fromMinecraft(level.dimension().identifier()).equals(world)) return level;
        }
        return null;
    }
}
