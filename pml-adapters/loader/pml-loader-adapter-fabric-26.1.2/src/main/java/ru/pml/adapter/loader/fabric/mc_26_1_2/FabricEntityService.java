package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.entity.v1.Entity;
import ru.pml.api.entity.v1.Player;
import ru.pml.core.entity.v1.AbstractEntityService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

final class FabricEntityService extends AbstractEntityService {
    private final Supplier<MinecraftServer> server;

    FabricEntityService(Supplier<MinecraftServer> server) {
        this.server = server;
    }

    @Override
    public @NotNull Collection<? extends Player> onlinePlayers() {
        MinecraftServer s = server.get();
        if (s == null) return Collections.emptyList();
        List<Player> out = new ArrayList<Player>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            out.add(FabricPlayer.wrap(server, p));
        }
        return out;
    }

    @Override
    public @NotNull Optional<Entity> spawn(@NotNull ru.pml.api.base.Identifier entityType, @NotNull ru.pml.api.server.v1.Position position) {
        MinecraftServer s = server.get();
        if (s == null || entityType == null || position == null) return Optional.empty();
        try {
            net.minecraft.server.level.ServerLevel level = null;
            for (net.minecraft.server.level.ServerLevel l : s.getAllLevels()) {
                if (FabricIdentifiers.fromMinecraft(l.dimension().identifier()).equals(position.world())) { level = l; break; }
            }
            if (level == null) return Optional.empty();
            net.minecraft.world.entity.EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(FabricIdentifiers.toMinecraft(entityType));
            if (type == null) return Optional.empty();
            net.minecraft.world.entity.Entity e = null;
            try { e = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND); } catch (Throwable ignored) {}
            if (e == null) return Optional.empty();
            e.setPos(position.x(), position.y(), position.z());
            e.setYRot(position.yaw());
            e.setXRot(position.pitch());
            level.addFreshEntity(e);
            ru.pml.api.entity.v1.Entity wrapped = FabricEntity.wrap(e);
            return Optional.ofNullable(wrapped != null ? wrapped : new FabricEntity(e));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public @NotNull Optional<Entity> entity(@NotNull UUID uuid) {
        Optional<Player> p = player(uuid);
        if (p.isPresent()) return Optional.<Entity>of(p.get());
        MinecraftServer s = server.get();
        if (s == null) return Optional.empty();
        try {
            for (net.minecraft.server.level.ServerLevel level : s.getAllLevels()) {
                net.minecraft.world.entity.Entity e = level.getEntity(uuid);
                if (e != null) {
                    ru.pml.api.entity.v1.Entity wrapped = FabricEntity.wrap(e);
                    if (wrapped != null) return Optional.of(wrapped);
                }
            }
        } catch (Throwable ignored) {}
        return Optional.empty();
    }
}
