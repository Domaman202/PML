package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.scheduler.v1.ScheduledTask;

interface SchedulerBackend {
    void runGlobal(@NotNull Runnable task);
    @NotNull ScheduledTask runGlobalLater(@NotNull Runnable task, long delayTicks);
    @NotNull ScheduledTask runGlobalRepeating(@NotNull Runnable task, long initialDelayTicks, long periodTicks);
    void runAsync(@NotNull Runnable task);
    @NotNull ScheduledTask runAsyncLater(@NotNull Runnable task, long delayMillis);
    @NotNull ScheduledTask runAsyncRepeating(@NotNull Runnable task, long initialDelayMillis, long periodMillis);
    boolean isGlobalThread();
    void runAt(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task);
    @NotNull ScheduledTask runAtLater(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task, long delayTicks);
    @NotNull ScheduledTask runAtRepeating(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task, long initialDelayTicks, long periodTicks);
    boolean isOwnedByCurrentRegion(@NotNull World world, int chunkX, int chunkZ);
    void runForEntity(@NotNull Entity entity, @NotNull Runnable task);
    @NotNull ScheduledTask runForEntityLater(@NotNull Entity entity, @NotNull Runnable task, long delayTicks);
    @NotNull ScheduledTask runForEntityRepeating(@NotNull Entity entity, @NotNull Runnable task, long initialDelayTicks, long periodTicks);
}
