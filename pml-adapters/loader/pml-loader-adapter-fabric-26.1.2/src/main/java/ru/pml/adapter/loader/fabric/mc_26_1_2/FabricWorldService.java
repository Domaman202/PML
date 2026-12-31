package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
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
            BlockPos p = level.getRespawnData().pos();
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
        scheduler.runGlobal(task);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        return scheduler.isMainThread();
    }

    @Override
    public @NotNull Optional<Identifier> blockIdAt(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        ServerLevel level = level(position.world());
        if (level == null) return Optional.empty();
        try {
            BlockPos pos = new BlockPos((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
            net.minecraft.world.level.block.Block block = level.getBlockState(pos).getBlock();
            return Optional.of(FabricIdentifiers.fromMinecraft(BuiltInRegistries.BLOCK.getKey(block)));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public boolean setBlock(@NotNull Position position, @NotNull Identifier blockId) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(blockId, "blockId");
        ServerLevel level = level(position.world());
        if (level == null) return false;
        try {
            net.minecraft.world.level.block.Block block = BuiltInRegistries.BLOCK.getValue(FabricIdentifiers.toMinecraft(blockId));
            if (block == null) return false;
            BlockPos pos = new BlockPos((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
            return level.setBlock(pos, block.defaultBlockState(), 3);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public long time(@NotNull Identifier world) {
        ServerLevel level = level(world);
        if (level == null) return 0L;
        try {
            Object o = level.getClass().getMethod("getDayTime").invoke(level);
            if (o instanceof Number) return ((Number) o).longValue();
        } catch (Throwable ignored) {}
        try {
            Object o = level.getClass().getMethod("dayTime").invoke(level);
            if (o instanceof Number) return ((Number) o).longValue();
        } catch (Throwable ignored) {}
        return 0L;
    }

    @Override
    public void time(@NotNull Identifier world, long value) {
        ServerLevel level = level(world);
        if (level == null) return;
        try { level.getClass().getMethod("setDayTime", long.class).invoke(level, value); return; } catch (Throwable ignored) {}
        try { level.getClass().getMethod("setTimeOfDay", long.class).invoke(level, value); } catch (Throwable ignored) {}
    }

    @Override
    public boolean dropItem(@NotNull Position position, @NotNull ru.pml.api.inventory.v1.ItemStack stack) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(stack, "stack");
        ServerLevel level = level(position.world());
        if (level == null) return false;
        try {
            ItemStack mc = FabricInventoryService.toNative(stack, level.registryAccess());
            if (mc.isEmpty()) return false;
            ItemEntity entity = new ItemEntity(level, position.x(), position.y(), position.z(), mc);
            return level.addFreshEntity(entity);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public @NotNull ru.pml.api.world.v1.WeatherType weather(@NotNull Identifier world) {
        ServerLevel level = level(world);
        if (level == null) return ru.pml.api.world.v1.WeatherType.CLEAR;
        try {
            if (level.isThundering()) return ru.pml.api.world.v1.WeatherType.THUNDER;
            if (level.isRaining()) return ru.pml.api.world.v1.WeatherType.RAIN;
        } catch (Throwable ignored) {}
        return ru.pml.api.world.v1.WeatherType.CLEAR;
    }

    @Override
    public void weather(@NotNull Identifier world, @NotNull ru.pml.api.world.v1.WeatherType weather) {
        ServerLevel level = level(world);
        if (level == null || weather == null) return;
        try {
            int clear = (weather == ru.pml.api.world.v1.WeatherType.CLEAR) ? 6000 : 0;
            int rain = (weather == ru.pml.api.world.v1.WeatherType.CLEAR) ? 0 : 6000;
            boolean raining = weather != ru.pml.api.world.v1.WeatherType.CLEAR;
            boolean thundering = weather == ru.pml.api.world.v1.WeatherType.THUNDER;
            try {
                level.getClass().getMethod("setWeatherParameters", int.class, int.class, boolean.class, boolean.class)
                        .invoke(level, clear, rain, raining, thundering);
            } catch (NoSuchMethodException e) {
                // fallback: try individual setters
                try { level.getClass().getMethod("setRaining", boolean.class).invoke(level, raining); } catch (Throwable ignored) {}
                try { level.getClass().getMethod("setThundering", boolean.class).invoke(level, thundering); } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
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
