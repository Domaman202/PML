package ru.pml.adapter.loader.folia.mc_26_1_2;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Мост планировщика для Folia/Paper.
 *
 * <p>В Folia нет единого главного потока. Этот мост предоставляет безопасные примитивы
 * для планирования в global region, region, entity и async контекстах, а также небольшие
 * вспомогательные методы проверки потока/владения. Все методы планирования проверяют
 * аргументы и не пробрасывают исключения из callback-ов Folia.</p>
 */
public final class FoliaSchedulerBridge {
    private static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("SCHEDULER/FOLIA");

    /** Отменяемый дескриптор запланированной задачи. */
    public interface TaskHandle {
        /** Отменяет задачу (идемпотентно). */
        void cancel();

        /** @return {@code true}, если отмена была запрошена или задача отменена */
        boolean isCancelled();
    }

    private final Plugin plugin;

    public FoliaSchedulerBridge(@NotNull Plugin plugin) {
        if (plugin == null) throw new IllegalArgumentException("plugin must not be null");
        this.plugin = plugin;
    }

    /** @return владеющий плагин */
    public @NotNull Plugin plugin() {
        return plugin;
    }

    // ---------------------------------------------------------------------
    // Global region
    // ---------------------------------------------------------------------

    /** Выполняет задачу в планировщике global region Folia. */
    public void runGlobal(@NotNull Runnable task) {
        Runnable safe = safe("runGlobal", task);
        Bukkit.getGlobalRegionScheduler().execute(plugin, safe);
    }

    /** Выполняет задачу в global region с задержкой (в тиках). */
    public @NotNull TaskHandle runGlobalLater(@NotNull Runnable task, long delayTicks) {
        Runnable safe = safe("runGlobalLater", task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getGlobalRegionScheduler().runDelayed(plugin,
                t -> { if (!cancelled.get()) safe.run(); },
                Math.max(1L, delayTicks));
        return wrap(st, cancelled);
    }

    /** Выполняет повторяющуюся задачу в планировщике global region (в тиках). */
    public @NotNull TaskHandle runGlobalRepeating(@NotNull Runnable task, long initialDelayTicks, long periodTicks) {
        Runnable safe = safe("runGlobalRepeating", task);
        validatePeriod(periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin,
                t -> { if (!cancelled.get()) safe.run(); },
                Math.max(1L, initialDelayTicks),
                Math.max(1L, periodTicks));
        return wrap(st, cancelled);
    }

    // ---------------------------------------------------------------------
    // Async
    // ---------------------------------------------------------------------

    /** Выполняет асинхронную задачу. */
    public void runAsync(@NotNull Runnable task) {
        Runnable safe = safe("runAsync", task);
        Bukkit.getAsyncScheduler().runNow(plugin, st -> safe.run());
    }

    /** Выполняет асинхронную задачу с задержкой. */
    public @NotNull TaskHandle runAsyncLater(@NotNull Runnable task, long delay, @NotNull TimeUnit unit) {
        Runnable safe = safe("runAsyncLater", task);
        if (unit == null) throw new IllegalArgumentException("unit must not be null");
        if (delay < 0) throw new IllegalArgumentException("delay must not be negative: " + delay);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getAsyncScheduler().runDelayed(plugin,
                t -> { if (!cancelled.get()) safe.run(); },
                delay, unit);
        return wrap(st, cancelled);
    }

    /** Выполняет повторяющуюся асинхронную задачу. */
    public @NotNull TaskHandle runAsyncRepeating(@NotNull Runnable task, long initialDelay, long period, @NotNull TimeUnit unit) {
        Runnable safe = safe("runAsyncRepeating", task);
        if (unit == null) throw new IllegalArgumentException("unit must not be null");
        if (initialDelay < 0) throw new IllegalArgumentException("initialDelay must not be negative: " + initialDelay);
        if (period <= 0) throw new IllegalArgumentException("period must be positive: " + period);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getAsyncScheduler().runAtFixedRate(plugin,
                t -> { if (!cancelled.get()) safe.run(); },
                initialDelay, period, unit);
        return wrap(st, cancelled);
    }

    /** Отменяет асинхронные задачи этого плагина, запланированные через async-планировщик Folia. */
    public void cancelAsyncTasks() {
        try {
            Bukkit.getAsyncScheduler().cancelTasks(plugin);
        } catch (Throwable ignored) {
            // no-op
        }
    }

    // ---------------------------------------------------------------------
    // Region (location / chunk)
    // ---------------------------------------------------------------------

    /** Выполняет задачу в регионе, которому принадлежит локация. */
    public void runAt(@NotNull Location location, @NotNull Runnable task) {
        Runnable safe = safe("runAt", task);
        Location loc = requireLocation(location);
        World world = requireWorld(loc);
        Bukkit.getRegionScheduler().execute(plugin, world, chunkX(loc), chunkZ(loc), safe);
    }

    /** Выполняет задачу в регионе, которому принадлежит чанк. */
    public void runAt(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task) {
        Runnable safe = safe("runAt(chunk)", task);
        if (world == null) throw new IllegalArgumentException("world must not be null");
        Bukkit.getRegionScheduler().execute(plugin, world, chunkX, chunkZ, safe);
    }

    /** Выполняет задачу в регионе локации с задержкой (в тиках). */
    public @NotNull TaskHandle runAtLater(@NotNull Location location, @NotNull Runnable task, long delayTicks) {
        Runnable safe = safe("runAtLater", task);
        Location loc = requireLocation(location);
        World world = requireWorld(loc);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getRegionScheduler().runDelayed(plugin, world, chunkX(loc), chunkZ(loc),
                t -> { if (!cancelled.get()) safe.run(); },
                Math.max(1L, delayTicks));
        return wrap(st, cancelled);
    }

    /** Выполняет повторяющуюся задачу в регионе локации (в тиках). */
    public @NotNull TaskHandle runAtRepeating(@NotNull Location location, @NotNull Runnable task,
                                              long initialDelayTicks, long periodTicks) {
        Runnable safe = safe("runAtRepeating", task);
        Location loc = requireLocation(location);
        World world = requireWorld(loc);
        validatePeriod(periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getRegionScheduler().runAtFixedRate(plugin, world, chunkX(loc), chunkZ(loc),
                t -> { if (!cancelled.get()) safe.run(); },
                Math.max(1L, initialDelayTicks),
                Math.max(1L, periodTicks));
        return wrap(st, cancelled);
    }

    /** Выполняет повторяющуюся задачу в регионе чанка (в тиках). */
    public @NotNull TaskHandle runAtRepeating(@NotNull World world, int chunkX, int chunkZ, @NotNull Runnable task,
                                              long initialDelayTicks, long periodTicks) {
        Runnable safe = safe("runAtRepeating(chunk)", task);
        if (world == null) throw new IllegalArgumentException("world must not be null");
        validatePeriod(periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = Bukkit.getRegionScheduler().runAtFixedRate(plugin, world, chunkX, chunkZ,
                t -> { if (!cancelled.get()) safe.run(); },
                Math.max(1L, initialDelayTicks),
                Math.max(1L, periodTicks));
        return wrap(st, cancelled);
    }

    // ---------------------------------------------------------------------
    // Entity
    // ---------------------------------------------------------------------

    /**
     * Выполняет задачу в планировщике сущности.
     *
     * @param retired callback, вызываемый если сущность была удалена (retired) до выполнения (может быть {@code null})
     * @return {@code true}, если задача была запланирована
     */
    public boolean runFor(@NotNull Entity entity, @NotNull Runnable task, @Nullable Runnable retired) {
        Runnable safe = safe("runFor", task);
        Entity e = requireEntity(entity);
        return e.getScheduler().execute(plugin, safe, safeRetired(retired), 1L);
    }

    /** Выполняет задачу в планировщике сущности (без retired-callback). */
    public boolean runFor(@NotNull Entity entity, @NotNull Runnable task) {
        return runFor(entity, task, null);
    }

    /** Выполняет отложенную задачу в планировщике сущности. */
    public @Nullable TaskHandle runForLater(@NotNull Entity entity, @NotNull Runnable task,
                                            long delayTicks, @Nullable Runnable retired) {
        Runnable safe = safe("runForLater", task);
        Entity e = requireEntity(entity);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = e.getScheduler().runDelayed(plugin,
                t -> { if (!cancelled.get()) safe.run(); },
                safeRetired(retired),
                Math.max(1L, delayTicks));
        return st == null ? null : wrap(st, cancelled);
    }

    /** Выполняет отложенную задачу в планировщике сущности (без retired-callback). */
    public @Nullable TaskHandle runForLater(@NotNull Entity entity, @NotNull Runnable task, long delayTicks) {
        return runForLater(entity, task, delayTicks, null);
    }

    /** Выполняет повторяющуюся задачу в планировщике сущности. */
    public @Nullable TaskHandle runForRepeating(@NotNull Entity entity, @NotNull Runnable task,
                                                long initialDelayTicks, long periodTicks,
                                                @Nullable Runnable retired) {
        Runnable safe = safe("runForRepeating", task);
        Entity e = requireEntity(entity);
        validatePeriod(periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        ScheduledTask st = e.getScheduler().runAtFixedRate(plugin,
                t -> { if (!cancelled.get()) safe.run(); },
                safeRetired(retired),
                Math.max(1L, initialDelayTicks),
                Math.max(1L, periodTicks));
        return st == null ? null : wrap(st, cancelled);
    }

    /** Выполняет повторяющуюся задачу в планировщике сущности (без retired-callback). */
    public @Nullable TaskHandle runForRepeating(@NotNull Entity entity, @NotNull Runnable task,
                                                long initialDelayTicks, long periodTicks) {
        return runForRepeating(entity, task, initialDelayTicks, periodTicks, null);
    }

    // ---------------------------------------------------------------------
    // Thread / ownership helpers
    // ---------------------------------------------------------------------

    /** @return {@code true}, если текущий поток — global tick thread Folia */
    public boolean isGlobalTickThread() {
        try {
            return Bukkit.isGlobalTickThread();
        } catch (Throwable t) {
            return false;
        }
    }

    /** @return {@code true}, если текущий поток владеет регионом локации */
    public boolean isOwnedByCurrentRegion(@NotNull Location location) {
        Location loc = requireLocation(location);
        World world = requireWorld(loc);
        try {
            return Bukkit.isOwnedByCurrentRegion(loc);
        } catch (Throwable ignored) {
            // Fallback to chunk-based check.
        }
        return isOwnedByCurrentRegion(world, loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
    }

    /** @return {@code true}, если текущий поток владеет регионом позиции блока */
    public boolean isOwnedByCurrentRegion(@NotNull World world, int blockX, int blockY, int blockZ) {
        if (world == null) throw new IllegalArgumentException("world must not be null");
        return isOwnedByCurrentRegion(world, blockX >> 4, blockZ >> 4);
    }

    /** @return {@code true}, если текущий поток владеет регионом чанка */
    public boolean isOwnedByCurrentRegion(@NotNull World world, int chunkX, int chunkZ) {
        if (world == null) throw new IllegalArgumentException("world must not be null");
        try {
            return Bukkit.isOwnedByCurrentRegion(world, chunkX, chunkZ);
        } catch (Throwable t) {
            return false;
        }
    }

    /** @return {@code true}, если текущий поток владеет регионом сущности */
    public boolean isOwnedByCurrentRegion(@NotNull Entity entity) {
        Entity e = requireEntity(entity);
        try {
            return Bukkit.isOwnedByCurrentRegion(e);
        } catch (Throwable t) {
            // Best-effort fallback: check entity location.
            try {
                Location loc = e.getLocation();
                if (loc != null && loc.getWorld() != null) {
                    return Bukkit.isOwnedByCurrentRegion(loc);
                }
            } catch (Throwable ignored) {
                // no-op
            }
            return false;
        }
    }

    // ---------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------

    private static @NotNull TaskHandle wrap(@NotNull final ScheduledTask task, @NotNull final AtomicBoolean cancelled) {
        if (task == null) throw new IllegalArgumentException("task must not be null");
        return new TaskHandle() {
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
        };
    }

    private Runnable safe(final String name, final Runnable task) {
        if (task == null) throw new IllegalArgumentException("task must not be null");
        return new Runnable() {
            @Override
            public void run() {
                try {
                    task.run();
                } catch (Throwable t) {
                    try {
                        plugin.getLogger().severe("[PML] FoliaSchedulerBridge task '" + name + "' failed: " + t);
                        LOG.error("Exception", t);
                    } catch (Throwable ignored) {
                        // no-op
                    }
                }
            }
        };
    }

    private static @Nullable Runnable safeRetired(final Runnable retired) {
        if (retired == null) return null;
        return new Runnable() {
            @Override
            public void run() {
                try {
                    retired.run();
                } catch (Throwable ignored) {
                    // no-op
                }
            }
        };
    }

    private static void validatePeriod(long periodTicks) {
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
    }

    private static @NotNull Location requireLocation(Location location) {
        if (location == null) throw new IllegalArgumentException("location must not be null");
        return location;
    }

    private static @NotNull World requireWorld(Location location) {
        World world = location.getWorld();
        if (world == null) throw new IllegalArgumentException("location.world must not be null");
        return world;
    }

    private static @NotNull Entity requireEntity(Entity entity) {
        if (entity == null) throw new IllegalArgumentException("entity must not be null");
        return entity;
    }

    private static int chunkX(Location loc) {
        return loc.getBlockX() >> 4;
    }

    private static int chunkZ(Location loc) {
        return loc.getBlockZ() >> 4;
    }
}
