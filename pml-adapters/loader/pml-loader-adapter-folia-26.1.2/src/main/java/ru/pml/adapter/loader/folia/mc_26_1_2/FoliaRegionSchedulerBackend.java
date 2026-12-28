package ru.pml.adapter.loader.folia.mc_26_1_2;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

final class FoliaRegionSchedulerBackend implements SchedulerBackend {
    private final Plugin plugin;

    FoliaRegionSchedulerBackend(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void runGlobal(@NotNull Runnable task) {
        Bukkit.getGlobalRegionScheduler().execute(plugin, task);
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runGlobalLater(@NotNull Runnable task, long delayTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getGlobalRegionScheduler().runDelayed(plugin, t -> { if (!cancelled.get()) task.run(); }, delayTicks);
        return wrap(st, cancelled);
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runGlobalRepeating(@NotNull Runnable task, long initialDelayTicks, long periodTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, t -> { if (!cancelled.get()) task.run(); }, initialDelayTicks, periodTicks);
        return wrap(st, cancelled);
    }

    @Override
    public void runAsync(@NotNull Runnable task) {
        Bukkit.getAsyncScheduler().runNow(plugin, st -> task.run());
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runAsyncLater(@NotNull Runnable task, long delayMillis) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getAsyncScheduler().runDelayed(plugin, t -> { if (!cancelled.get()) task.run(); }, delayMillis, TimeUnit.MILLISECONDS);
        return wrap(st, cancelled);
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runAsyncRepeating(@NotNull Runnable task, long initialDelayMillis, long periodMillis) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getAsyncScheduler().runAtFixedRate(plugin, t -> { if (!cancelled.get()) task.run(); }, initialDelayMillis, periodMillis, TimeUnit.MILLISECONDS);
        return wrap(st, cancelled);
    }

    @Override
    public boolean isGlobalThread() {
        return Bukkit.isGlobalTickThread();
    }

    @Override
    public void runAt(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task) {
        Bukkit.getRegionScheduler().execute(plugin, world, chunkX, chunkZ, task);
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runAtLater(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task, long delayTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getRegionScheduler().runDelayed(plugin, world, chunkX, chunkZ, t -> { if (!cancelled.get()) task.run(); }, delayTicks);
        return wrap(st, cancelled);
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runAtRepeating(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task, long initialDelayTicks, long periodTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getRegionScheduler().runAtFixedRate(plugin, world, chunkX, chunkZ, t -> { if (!cancelled.get()) task.run(); }, initialDelayTicks, periodTicks);
        return wrap(st, cancelled);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull World world, int chunkX, int chunkZ) {
        return Bukkit.isOwnedByCurrentRegion(world, chunkX, chunkZ);
    }

    @Override
    public void runForEntity(@NotNull Entity entity, @NotNull Runnable task) {
        entity.getScheduler().execute(plugin, task, null, 1L);
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runForEntityLater(@NotNull Entity entity, @NotNull Runnable task, long delayTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = entity.getScheduler().runDelayed(plugin, t -> { if (!cancelled.get()) task.run(); }, null, delayTicks);
        if (st == null) return FoliaSchedulerService.wrapBukkit(null, cancelled);
        return wrap(st, cancelled);
    }

    @Override
    public @NotNull ru.pml.api.scheduler.v1.ScheduledTask runForEntityRepeating(@NotNull Entity entity, @NotNull Runnable task, long initialDelayTicks, long periodTicks) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = entity.getScheduler().runAtFixedRate(plugin, t -> { if (!cancelled.get()) task.run(); }, null, initialDelayTicks, periodTicks);
        if (st == null) return FoliaSchedulerService.wrapBukkit(null, cancelled);
        return wrap(st, cancelled);
    }

    private static ru.pml.api.scheduler.v1.ScheduledTask wrap(final ScheduledTask st, final AtomicBoolean cancelledFlag) {
        return new ru.pml.api.scheduler.v1.ScheduledTask() {
            @Override
            public void cancel() {
                cancelledFlag.set(true);
                if (st != null) st.cancel();
            }

            @Override
            public boolean isCancelled() {
                return cancelledFlag.get() || st == null || st.isCancelled();
            }
        };
    }
}
