package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.scheduler.v1.ScheduledTask;

import java.util.concurrent.atomic.AtomicBoolean;

final class BukkitSchedulerBackend implements SchedulerBackend {
    private final Plugin plugin;

    BukkitSchedulerBackend(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void runGlobal(@NotNull Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }

    @Override
    public @NotNull ScheduledTask runGlobalLater(@NotNull Runnable task, long delayTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!cancelled.get()) task.run(); }, delayTicks);
        return FoliaSchedulerService.wrapBukkit(bt, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runGlobalRepeating(@NotNull Runnable task, long initialDelayTicks, long periodTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (!cancelled.get()) task.run(); }, initialDelayTicks, periodTicks);
        return FoliaSchedulerService.wrapBukkit(bt, cancelled);
    }

    @Override
    public void runAsync(@NotNull Runnable task) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
    }

    @Override
    public @NotNull ScheduledTask runAsyncLater(@NotNull Runnable task, long delayMillis) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long delayTicks = Math.max(1L, (delayMillis + 49L) / 50L);
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> { if (!cancelled.get()) task.run(); }, delayTicks);
        return FoliaSchedulerService.wrapBukkit(bt, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runAsyncRepeating(@NotNull Runnable task, long initialDelayMillis, long periodMillis) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long initial = Math.max(1L, (initialDelayMillis + 49L) / 50L);
        long period = Math.max(1L, (periodMillis + 49L) / 50L);
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> { if (!cancelled.get()) task.run(); }, initial, period);
        return FoliaSchedulerService.wrapBukkit(bt, cancelled);
    }

    @Override
    public boolean isGlobalThread() {
        return Bukkit.isPrimaryThread();
    }

    @Override
    public void runAt(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }

    @Override
    public @NotNull ScheduledTask runAtLater(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task, long delayTicks) {
        return runGlobalLater(task, delayTicks);
    }

    @Override
    public @NotNull ScheduledTask runAtRepeating(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task, long initialDelayTicks, long periodTicks) {
        return runGlobalRepeating(task, initialDelayTicks, periodTicks);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull World world, int chunkX, int chunkZ) {
        return Bukkit.isPrimaryThread();
    }

    @Override
    public void runForEntity(@NotNull Entity entity, @NotNull Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }

    @Override
    public @NotNull ScheduledTask runForEntityLater(@NotNull Entity entity, @NotNull Runnable task, long delayTicks) {
        return runGlobalLater(task, delayTicks);
    }

    @Override
    public @NotNull ScheduledTask runForEntityRepeating(@NotNull Entity entity, @NotNull Runnable task, long initialDelayTicks, long periodTicks) {
        return runGlobalRepeating(task, initialDelayTicks, periodTicks);
    }
}
