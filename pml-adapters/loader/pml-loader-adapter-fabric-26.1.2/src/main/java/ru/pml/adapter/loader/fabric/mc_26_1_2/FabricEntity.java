package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.Position;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

class FabricEntity implements ru.pml.api.entity.v1.Entity {
    protected final Entity entity;

    FabricEntity(Entity entity) {
        this.entity = Objects.requireNonNull(entity, "entity");
    }

    static ru.pml.api.entity.v1.Entity wrap(Entity entity) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer) {
            return null; // handled by FabricPlayer
        }
        if (entity instanceof net.minecraft.world.entity.LivingEntity) {
            return new FabricLivingEntity((net.minecraft.world.entity.LivingEntity) entity);
        }
        return new FabricEntity(entity);
    }

    @Override public @NotNull UUID uniqueId() { return entity.getUUID(); }
    @Override public @NotNull String name() { try { return entity.getName().getString(); } catch (Throwable t) { return entity.getType().toString(); } }

    @Override
    public @NotNull Identifier typeId() {
        try {
            return FabricIdentifiers.fromMinecraft(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        } catch (Throwable t) {
            return Identifier.mc("unknown");
        }
    }

    @Override
    public @NotNull Optional<Position> position() {
        try {
            ServerLevel level = (ServerLevel) entity.level();
            Identifier world = FabricIdentifiers.fromMinecraft(level.dimension().identifier());
            return Optional.of(new Position(world, entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), entity.getXRot()));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public @NotNull Optional<Identifier> worldId() {
        try {
            ServerLevel level = (ServerLevel) entity.level();
            return Optional.of(FabricIdentifiers.fromMinecraft(level.dimension().identifier()));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public boolean teleport(@NotNull Position position) {
        try {
            Objects.requireNonNull(position, "position");
            if (!(entity.level() instanceof ServerLevel)) return false;
            net.minecraft.server.MinecraftServer srv = ((ServerLevel) entity.level()).getServer();
            if (srv == null) return false;
            ServerLevel target = null;
            for (ServerLevel level : srv.getAllLevels()) {
                if (FabricIdentifiers.fromMinecraft(level.dimension().identifier()).equals(position.world())) { target = level; break; }
            }
            if (target == null) return false;
            entity.teleportTo(target, position.x(), position.y(), position.z(), java.util.Collections.emptySet(), position.yaw(), position.pitch(), false);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override public boolean isValid() { try { return !entity.isRemoved(); } catch (Throwable t) { return false; } }
    @Override public void remove() { try { entity.discard(); } catch (Throwable ignored) {} }
    @Override public @NotNull Object handle() { return entity; }
}
