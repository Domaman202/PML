package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ServerLevelData;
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
        return Optional.of(FabricIdentifiers.fromMinecraft(s.overworld().dimension().identifier()));
    }

    @Override
    public @NotNull Optional<Position> spawn(@NotNull Identifier world) {
        ServerLevel level = level(world);
        if (level == null) return Optional.empty();
        BlockPos p = level.getRespawnData().pos();
        return Optional.of(new Position(world, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0f, 0f));
    }

    @Override
    public boolean teleport(@NotNull PlayerAudience player, @NotNull Position position) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(position, "position");
        MinecraftServer s = server.get();
        if (s == null || player.uniqueId() == null) return false;
        ServerPlayer p = s.getPlayerList().getPlayer(player.uniqueId());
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
        BlockPos pos = new BlockPos((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
        net.minecraft.world.level.block.Block block = level.getBlockState(pos).getBlock();
        return Optional.of(FabricIdentifiers.fromMinecraft(BuiltInRegistries.BLOCK.getKey(block)));
    }

    @Override
    public boolean setBlock(@NotNull Position position, @NotNull Identifier blockId) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(blockId, "blockId");
        ServerLevel level = level(position.world());
        if (level == null) return false;
        net.minecraft.world.level.block.Block block = BuiltInRegistries.BLOCK.getValue(FabricIdentifiers.toMinecraft(blockId));
        if (block == null) return false;
        BlockPos pos = new BlockPos((int) Math.floor(position.x()), (int) Math.floor(position.y()), (int) Math.floor(position.z()));
        return level.setBlock(pos, block.defaultBlockState(), 3);
    }

    @Override
    public long time(@NotNull Identifier world) {
        ServerLevel level = level(world);
        if (level == null) return 0L;
        LevelData data = level.getLevelData();
        return data != null ? data.getGameTime() : 0L;
    }

    @Override
    public void time(@NotNull Identifier world, long value) {
        ServerLevel level = level(world);
        if (level == null) return;
        LevelData data = level.getLevelData();
        if (data instanceof ServerLevelData) ((ServerLevelData) data).setGameTime(value);
    }

    @Override
    public boolean dropItem(@NotNull Position position, @NotNull ru.pml.api.inventory.v1.ItemStack stack) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(stack, "stack");
        ServerLevel level = level(position.world());
        if (level == null) return false;
        ItemStack mc = FabricInventoryService.toNative(stack, level.registryAccess());
        if (mc.isEmpty()) return false;
        ItemEntity entity = new ItemEntity(level, position.x(), position.y(), position.z(), mc);
        return level.addFreshEntity(entity);
    }

    @Override
    public @NotNull ru.pml.api.world.v1.WeatherType weather(@NotNull Identifier world) {
        ServerLevel level = level(world);
        if (level == null) return ru.pml.api.world.v1.WeatherType.CLEAR;
        // WeatherData — авторитетный источник: обновляется синхронно в setter,
        // тогда как level.isRaining()/isThundering() зависят от интерполяции
        // oRainLevel->rainLevel и могут вернуть старое значение в том же тике.
        MinecraftServer s = server.get();
        WeatherData data = s != null ? s.getWeatherData() : null;
        if (data != null) {
            if (data.isThundering()) return ru.pml.api.world.v1.WeatherType.THUNDER;
            if (data.isRaining()) return ru.pml.api.world.v1.WeatherType.RAIN;
            return ru.pml.api.world.v1.WeatherType.CLEAR;
        }
        if (level.isThundering()) return ru.pml.api.world.v1.WeatherType.THUNDER;
        if (level.isRaining()) return ru.pml.api.world.v1.WeatherType.RAIN;
        return ru.pml.api.world.v1.WeatherType.CLEAR;
    }

    @Override
    public void weather(@NotNull Identifier world, @NotNull ru.pml.api.world.v1.WeatherType weather) {
        ServerLevel level = level(world);
        if (level == null || weather == null) return;
        boolean raining = weather != ru.pml.api.world.v1.WeatherType.CLEAR;
        boolean thundering = weather == ru.pml.api.world.v1.WeatherType.THUNDER;
        MinecraftServer s = server.get();
        WeatherData data = s != null ? s.getWeatherData() : null;
        if (data != null) {
            data.setClearWeatherTime(raining ? 0 : 6000);
            data.setRaining(raining);
            data.setThundering(thundering);
            data.setRainTime(raining ? 6000 : 0);
            data.setThunderTime(thundering ? 6000 : 0);
        }
        level.setRainLevel(raining ? 1.0F : 0.0F);
        level.setThunderLevel(thundering ? 1.0F : 0.0F);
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
