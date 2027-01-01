package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.scheduler.v1.ScheduledTask;
import ru.pml.api.scheduler.v1.Scheduler;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Scheduler implementation for Folia/Paper/Bukkit.
 *
 * <p>Prefers Folia region schedulers when available. Falls back to legacy Bukkit scheduler
 * on platforms without Folia threaded-region API.</p>
 */
public final class FoliaSchedulerService implements Scheduler {
    private static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("SCHEDULER/FOLIA");

    private final Plugin plugin;
    private final SchedulerBackend backend;
    private final boolean folia;
    private final AtomicLong tick = new AtomicLong(0L);
    private final ScheduledTask tickCounter;

    public FoliaSchedulerService(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        SchedulerBackend selected;
        boolean foliaDetected;
        try {
            selected = new FoliaRegionSchedulerBackend(plugin);
            foliaDetected = true;
        } catch (Throwable t) {
            LOG.warn("Folia scheduler backend unavailable, falling back to Bukkit scheduler: " + t);
            selected = new BukkitSchedulerBackend(plugin);
            foliaDetected = false;
        }
        this.backend = selected;
        this.folia = foliaDetected;
        LOG.info("[PML] Scheduler backend: " + (folia ? "Folia region schedulers" : "Bukkit scheduler fallback"));
        this.tickCounter = runGlobalRepeating(1L, 1L, tick::incrementAndGet);
    }

    @Override
    public void runGlobal(@NotNull Runnable task) {
        Runnable safe = safe(task);
        try { backend.runGlobal(safe); }
        catch (Throwable t) { LOG.warn("runGlobal failed, using Bukkit fallback: " + t); Bukkit.getScheduler().runTask(plugin, safe); }
    }

    /** Выполняет задачу в главном потоке сервера (требуется для World.setTime()/setWeather() на Folia). */
    public void runMainThread(@NotNull Runnable task) {
        Bukkit.getScheduler().runTask(plugin, safe(task));
    }

    @Override
    public @NotNull ScheduledTask runGlobalLater(long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        long delay = Math.max(1L, delayTicks);
        try { return backend.runGlobalLater(safe, delay); }
        catch (Throwable t) {
            LOG.warn("runGlobalLater failed, using Bukkit fallback: " + t);
            final AtomicBoolean cancelled = new AtomicBoolean(false);
            return wrapBukkit(Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!cancelled.get()) safe.run(); }, delay), cancelled);
        }
    }

    @Override
    public @NotNull ScheduledTask runGlobalRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        long initial = Math.max(1L, initialDelayTicks);
        long period = Math.max(1L, periodTicks);
        try { return backend.runGlobalRepeating(safe, initial, period); }
        catch (Throwable t) {
            LOG.warn("runGlobalRepeating failed, using Bukkit fallback: " + t);
            final AtomicBoolean cancelled = new AtomicBoolean(false);
            return wrapBukkit(Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (!cancelled.get()) safe.run(); }, initial, period), cancelled);
        }
    }

    @Override
    public void runAsync(@NotNull Runnable task) {
        Runnable safe = safe(task);
        try { backend.runAsync(safe); }
        catch (Throwable t) { LOG.warn("runAsync failed, using Bukkit fallback: " + t); Bukkit.getScheduler().runTaskAsynchronously(plugin, safe); }
    }

    @Override
    public @NotNull ScheduledTask runAsyncLater(long delayMillis, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (delayMillis < 0) throw new IllegalArgumentException("delayMillis must not be negative: " + delayMillis);
        try { return backend.runAsyncLater(safe, delayMillis); }
        catch (Throwable t) {
            LOG.warn("runAsyncLater failed, using Bukkit fallback: " + t);
            final AtomicBoolean cancelled = new AtomicBoolean(false);
            long delayTicks = Math.max(1L, (delayMillis + 49L) / 50L);
            return wrapBukkit(Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> { if (!cancelled.get()) safe.run(); }, delayTicks), cancelled);
        }
    }

    @Override
    public @NotNull ScheduledTask runAsyncRepeating(long initialDelayMillis, long periodMillis, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (initialDelayMillis < 0) throw new IllegalArgumentException("initialDelayMillis must not be negative: " + initialDelayMillis);
        if (periodMillis <= 0) throw new IllegalArgumentException("periodMillis must be positive: " + periodMillis);
        try { return backend.runAsyncRepeating(safe, initialDelayMillis, periodMillis); }
        catch (Throwable t) {
            LOG.warn("runAsyncRepeating failed, using Bukkit fallback: " + t);
            final AtomicBoolean cancelled = new AtomicBoolean(false);
            long initial = Math.max(1L, (initialDelayMillis + 49L) / 50L);
            long period = Math.max(1L, (periodMillis + 49L) / 50L);
            return wrapBukkit(Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> { if (!cancelled.get()) safe.run(); }, initial, period), cancelled);
        }
    }

    @Override
    public boolean isMainThread() {
        try { return backend.isGlobalThread(); } catch (Throwable ignored) {}
        try { return Bukkit.isPrimaryThread(); } catch (Throwable t) { return false; }
    }

    @Override
    public long currentTick() { return tick.get(); }

    public void shutdown() {
        try { if (tickCounter != null) tickCounter.cancel(); } catch (Throwable ignored) {}
    }

    @Override
    public void runFor(@NotNull Object ownerHandle, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (ownerHandle instanceof Entity) {
            try { backend.runForEntity((Entity) ownerHandle, safe); return; }
            catch (Throwable t) { LOG.warn("runFor(entity) failed, fallback: " + t); Bukkit.getScheduler().runTask(plugin, safe); return; }
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) { runAt(w, loc.getBlockX(), loc.getBlockZ(), safe); return; }
        }
        runGlobal(safe);
    }

    @Override
    public @NotNull ScheduledTask runForLater(@NotNull Object ownerHandle, long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        long delay = Math.max(1L, delayTicks);
        if (ownerHandle instanceof Entity) {
            try { return backend.runForEntityLater((Entity) ownerHandle, safe, delay); }
            catch (Throwable t) { LOG.warn("runForLater(entity) failed, fallback: " + t); return runGlobalLater(delayTicks, safe); }
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) return runAtLater(w, loc.getBlockX(), loc.getBlockZ(), delayTicks, safe);
        }
        return runGlobalLater(delayTicks, task);
    }

    @Override
    public @NotNull ScheduledTask runForRepeating(@NotNull Object ownerHandle, long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        long initial = Math.max(1L, initialDelayTicks);
        long period = Math.max(1L, periodTicks);
        if (ownerHandle instanceof Entity) {
            try { return backend.runForEntityRepeating((Entity) ownerHandle, safe, initial, period); }
            catch (Throwable t) { LOG.warn("runForRepeating(entity) failed, fallback: " + t); return runGlobalRepeating(initialDelayTicks, periodTicks, safe); }
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) return runAtRepeating(w, loc.getBlockX(), loc.getBlockZ(), initialDelayTicks, periodTicks, safe);
        }
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    @Override
    public void runAt(@NotNull String worldName, int blockX, int blockZ, @NotNull Runnable task) {
        Runnable safe = safe(task);
        org.bukkit.World w = org.bukkit.Bukkit.getWorld(worldName);
        if (w == null) {
            for (org.bukkit.World ww : org.bukkit.Bukkit.getWorlds()) {
                if (ww != null && (ww.getName().equalsIgnoreCase(worldName) || String.valueOf(ww.getKey()).equalsIgnoreCase(worldName))) { w = ww; break; }
            }
        }
        if (w != null) { runAt((Object) w, blockX, blockZ, safe); return; }
        runGlobal(safe);
    }

    @Override
    public void runAt(@NotNull Object worldHandle, int blockX, int blockZ, @NotNull Runnable task) {
        Runnable safe = safe(task);
        World w = resolveWorld(worldHandle);
        if (w != null) {
            try { backend.runAt(w, blockX >> 4, blockZ >> 4, safe); return; }
            catch (Throwable t) { LOG.warn("runAt failed, fallback: " + t); Bukkit.getScheduler().runTask(plugin, safe); return; }
        }
        runGlobal(safe);
    }

    @Override
    public @NotNull ScheduledTask runAtLater(@NotNull Object worldHandle, int blockX, int blockZ, long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        long delay = Math.max(1L, delayTicks);
        World w = resolveWorld(worldHandle);
        if (w != null) {
            try { return backend.runAtLater(w, blockX >> 4, blockZ >> 4, safe, delay); }
            catch (Throwable t) { LOG.warn("runAtLater failed, fallback: " + t); return runGlobalLater(delayTicks, safe); }
        }
        return runGlobalLater(delayTicks, task);
    }

    @Override
    public @NotNull ScheduledTask runAtRepeating(@NotNull Object worldHandle, int blockX, int blockZ, long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        long initial = Math.max(1L, initialDelayTicks);
        long period = Math.max(1L, periodTicks);
        World w = resolveWorld(worldHandle);
        if (w != null) {
            try { return backend.runAtRepeating(w, blockX >> 4, blockZ >> 4, safe, initial, period); }
            catch (Throwable t) { LOG.warn("runAtRepeating failed, fallback: " + t); return runGlobalRepeating(initialDelayTicks, periodTicks, safe); }
        }
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Object worldHandle, int blockX, int blockZ) {
        try {
            World w = resolveWorld(worldHandle);
            if (w == null) return false;
            return backend.isOwnedByCurrentRegion(w, blockX >> 4, blockZ >> 4);
        } catch (Throwable ignored) {
            return isMainThread();
        }
    }

    private static World resolveWorld(Object worldHandle) {
        if (worldHandle instanceof World) return (World) worldHandle;
        if (worldHandle instanceof String) return Bukkit.getWorld((String) worldHandle);
        if (worldHandle instanceof Location) return ((Location) worldHandle).getWorld();
        return null;
    }

    static ScheduledTask wrapBukkit(final org.bukkit.scheduler.BukkitTask task, final AtomicBoolean cancelledFlag) {
        return new ScheduledTask() {
            @Override public void cancel() { cancelledFlag.set(true); if (task != null) task.cancel(); }
            @Override public boolean isCancelled() { return cancelledFlag.get() || task == null || task.isCancelled(); }
        };
    }

    static Runnable safe(final Runnable task) {
        return () -> {
            try { task.run(); } catch (Throwable t) { LOG.error("Task error", t); }
        };
    }
}
