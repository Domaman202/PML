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
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Folia implementation of the portable {@link Scheduler} API.
 *
 * <p>Global tasks are dispatched to Folia's global region scheduler. Async tasks use
 * Folia's async scheduler. Region/entity-specific scheduling is exposed by
 * {@link FoliaSchedulerBridge} (platform service).</p>
 */
public final class FoliaSchedulerService implements Scheduler {
    private static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("SCHEDULER/FOLIA");

    private final Plugin plugin;
    private final AtomicLong tick = new AtomicLong(0L);
    private final ScheduledTask tickCounter;

    public FoliaSchedulerService(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        // Best-effort tick counter on global region.
        this.tickCounter = runGlobalRepeating(1L, 1L, new Runnable() {
            @Override
            public void run() {
                tick.incrementAndGet();
            }
        });
    }

    @Override
    public void runGlobal(@NotNull Runnable task) {
        Runnable safe = safe(task);
        Bukkit.getGlobalRegionScheduler().execute(plugin, safe);
    }

    @Override
    public @NotNull ScheduledTask runGlobalLater(long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        io.papermc.paper.threadedregions.scheduler.ScheduledTask st =
                Bukkit.getGlobalRegionScheduler().runDelayed(plugin,
                        t -> { if (!cancelled.get()) safe.run(); },
                        Math.max(1L, delayTicks));
        return wrap(st, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runGlobalRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        io.papermc.paper.threadedregions.scheduler.ScheduledTask st =
                Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin,
                        t -> { if (!cancelled.get()) safe.run(); },
                        Math.max(1L, initialDelayTicks),
                        Math.max(1L, periodTicks));
        return wrap(st, cancelled);
    }

    @Override
    public void runAsync(@NotNull Runnable task) {
        Runnable safe = safe(task);
        Bukkit.getAsyncScheduler().runNow(plugin, st -> safe.run());
    }

    @Override
    public @NotNull ScheduledTask runAsyncLater(long delayMillis, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (delayMillis < 0) throw new IllegalArgumentException("delayMillis must not be negative: " + delayMillis);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        io.papermc.paper.threadedregions.scheduler.ScheduledTask st =
                Bukkit.getAsyncScheduler().runDelayed(plugin,
                        t -> { if (!cancelled.get()) safe.run(); },
                        delayMillis, TimeUnit.MILLISECONDS);
        return wrap(st, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runAsyncRepeating(long initialDelayMillis, long periodMillis, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (initialDelayMillis < 0) throw new IllegalArgumentException("initialDelayMillis must not be negative: " + initialDelayMillis);
        if (periodMillis <= 0) throw new IllegalArgumentException("periodMillis must be positive: " + periodMillis);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        io.papermc.paper.threadedregions.scheduler.ScheduledTask st =
                Bukkit.getAsyncScheduler().runAtFixedRate(plugin,
                        t -> { if (!cancelled.get()) safe.run(); },
                        initialDelayMillis, periodMillis, TimeUnit.MILLISECONDS);
        return wrap(st, cancelled);
    }

    @Override
    public boolean isMainThread() {
        try {
            return Bukkit.isGlobalTickThread();
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public long currentTick() {
        return tick.get();
    }

    @Override
    public void runFor(@NotNull Object ownerHandle, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (ownerHandle instanceof Entity) {
            ((Entity) ownerHandle).getScheduler().execute(plugin, safe, null, 1L);
            return;
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) {
                Bukkit.getRegionScheduler().execute(plugin, w, loc.getBlockX() >> 4, loc.getBlockZ() >> 4, safe);
                return;
            }
        }
        Bukkit.getGlobalRegionScheduler().execute(plugin, safe);
    }

    @Override
    public @NotNull ScheduledTask runForLater(@NotNull Object ownerHandle, long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long delay = Math.max(1L, delayTicks);
        if (ownerHandle instanceof Entity) {
            io.papermc.paper.threadedregions.scheduler.ScheduledTask st = ((Entity) ownerHandle).getScheduler().runDelayed(plugin,
                    t -> { if (!cancelled.get()) safe.run(); }, null, delay);
            if (st != null) return wrap(st, cancelled);
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) {
                io.papermc.paper.threadedregions.scheduler.ScheduledTask st = Bukkit.getRegionScheduler().runDelayed(plugin, w,
                        loc.getBlockX() >> 4, loc.getBlockZ() >> 4,
                        t -> { if (!cancelled.get()) safe.run(); }, delay);
                return wrap(st, cancelled);
            }
        }
        return runGlobalLater(delayTicks, task);
    }

    @Override
    public @NotNull ScheduledTask runForRepeating(@NotNull Object ownerHandle, long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long initial = Math.max(1L, initialDelayTicks);
        long period = Math.max(1L, periodTicks);
        if (ownerHandle instanceof Entity) {
            io.papermc.paper.threadedregions.scheduler.ScheduledTask st = ((Entity) ownerHandle).getScheduler().runAtFixedRate(plugin,
                    t -> { if (!cancelled.get()) safe.run(); }, null, initial, period);
            if (st != null) return wrap(st, cancelled);
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) {
                io.papermc.paper.threadedregions.scheduler.ScheduledTask st = Bukkit.getRegionScheduler().runAtFixedRate(plugin, w,
                        loc.getBlockX() >> 4, loc.getBlockZ() >> 4,
                        t -> { if (!cancelled.get()) safe.run(); }, initial, period);
                return wrap(st, cancelled);
            }
        }
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    @Override
    public boolean isOwnedByCurrentThread(@NotNull Object ownerHandle) {
        if (ownerHandle instanceof Entity) {
            try {
                return Bukkit.isOwnedByCurrentRegion((Entity) ownerHandle);
            } catch (Throwable ignored) {
                return false;
            }
        }
        if (ownerHandle instanceof Location) {
            try {
                return Bukkit.isOwnedByCurrentRegion((Location) ownerHandle);
            } catch (Throwable ignored) {
                return false;
            }
        }
        return isMainThread();
    }

    @Override
    public void runAt(@NotNull Object worldHandle, int blockX, int blockZ, @NotNull Runnable task) {
        World w = requireWorld(worldHandle);
        Bukkit.getRegionScheduler().execute(plugin, w, blockX >> 4, blockZ >> 4, safe(task));
    }

    @Override
    public @NotNull ScheduledTask runAtLater(@NotNull Object worldHandle, int blockX, int blockZ, long delayTicks, @NotNull Runnable task) {
        World w = requireWorld(worldHandle);
        Runnable safe = safe(task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long delay = Math.max(1L, delayTicks);
        io.papermc.paper.threadedregions.scheduler.ScheduledTask st = Bukkit.getRegionScheduler().runDelayed(plugin, w,
                blockX >> 4, blockZ >> 4, t -> { if (!cancelled.get()) safe.run(); }, delay);
        return wrap(st, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runAtRepeating(@NotNull Object worldHandle, int blockX, int blockZ, long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        World w = requireWorld(worldHandle);
        Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long initial = Math.max(1L, initialDelayTicks);
        long period = Math.max(1L, periodTicks);
        io.papermc.paper.threadedregions.scheduler.ScheduledTask st = Bukkit.getRegionScheduler().runAtFixedRate(plugin, w,
                blockX >> 4, blockZ >> 4, t -> { if (!cancelled.get()) safe.run(); }, initial, period);
        return wrap(st, cancelled);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Object worldHandle, int blockX, int blockZ) {
        World w = requireWorld(worldHandle);
        try {
            return Bukkit.isOwnedByCurrentRegion(w, blockX, blockZ);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Cancels internal tasks (tick counter). */
    public void shutdown() {
        try {
            tickCounter.cancel();
        } catch (Throwable ignored) {
            // no-op
        }
    }

    private Runnable safe(final Runnable task) {
        Objects.requireNonNull(task, "task");
        final Runnable t = task;
        return new Runnable() {
            @Override
            public void run() {
                try {
                    t.run();
                } catch (Throwable ex) {
                    try {
                        plugin.getLogger().severe("[PML] Scheduler task failed: " + ex);
                        LOG.error("Exception", ex);
                    } catch (Throwable ignored) {
                        // no-op
                    }
                }
            }
        };
    }

    private static @NotNull World requireWorld(@NotNull Object worldHandle) {
        if (worldHandle instanceof World) return (World) worldHandle;
        throw new IllegalArgumentException("Expected Bukkit World handle, got: " + worldHandle.getClass().getName());
    }

    private static @NotNull ScheduledTask wrap(@NotNull final io.papermc.paper.threadedregions.scheduler.ScheduledTask task,
                                               @NotNull final AtomicBoolean cancelled) {
        return new ScheduledTask() {
            @Override
            public void cancel() {
                cancelled.set(true);
                try {
                    task.cancel();
                } catch (Throwable ignored) {
                    // no-op
                }
            }

            @Override
            public boolean isCancelled() {
                if (cancelled.get()) return true;
                try {
                    return task.isCancelled();
                } catch (Throwable t) {
                    return cancelled.get();
                }
            }

            @Override
            public String toString() {
                return "ScheduledTask{cancelled=" + isCancelled() + "}";
            }
        };
    }
}
