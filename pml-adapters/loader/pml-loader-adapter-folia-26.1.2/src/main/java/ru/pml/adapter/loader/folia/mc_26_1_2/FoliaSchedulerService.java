package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.scheduler.v1.ScheduledTask;
import ru.pml.api.scheduler.v1.Scheduler;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Scheduler implementation for Folia/Paper/Bukkit.
 *
 * <p>Prefers Folia region schedulers when available. Falls back to legacy Bukkit scheduler
 * on platforms without Folia threaded-region API.</p>
 */
public final class FoliaSchedulerService implements Scheduler {
    private static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("SCHEDULER/FOLIA");

    private final Plugin plugin;
    private final boolean folia;
    private final AtomicLong tick = new AtomicLong(0L);
    private final ScheduledTask tickCounter;

    public FoliaSchedulerService(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.folia = detectFolia();
        LOG.info("[PML] Scheduler backend: " + (folia ? "Folia region schedulers" : "Bukkit scheduler fallback"));
        // Best-effort tick counter.
        this.tickCounter = runGlobalRepeating(1L, 1L, new Runnable() {
            @Override
            public void run() {
                tick.incrementAndGet();
            }
        });
    }

    private static boolean detectFolia() {
        try {
            Bukkit.class.getMethod("getGlobalRegionScheduler");
            Bukkit.class.getMethod("getRegionScheduler");
            Bukkit.class.getMethod("getAsyncScheduler");
            Class.forName("io.papermc.paper.threadedregions.scheduler.ScheduledTask");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void runGlobal(@NotNull Runnable task) {
        Runnable safe = safe(task);
        if (folia) {
            try {
                Object global = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Method exec = global.getClass().getMethod("execute", Plugin.class, Runnable.class);
                exec.invoke(global, plugin, safe);
                return;
            } catch (Throwable t) {
                LOG.warn("Folia global execute failed, falling back to Bukkit scheduler: " + t);
            }
        }
        Bukkit.getScheduler().runTask(plugin, safe);
    }

    @Override
    public @NotNull ScheduledTask runGlobalLater(long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long delay = Math.max(1L, delayTicks);
        if (folia) {
            try {
                Object global = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Method m = findMethod(global.getClass(), "runDelayed", 3);
                Object st = m.invoke(global, plugin, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, delay);
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia global delayed failed, falling back: " + t);
            }
        }
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!cancelled.get()) safe.run(); }, delay);
        return wrapBukkit(bt, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runGlobalRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long initial = Math.max(1L, initialDelayTicks);
        long period = Math.max(1L, periodTicks);
        if (folia) {
            try {
                Object global = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Method m = findMethod(global.getClass(), "runAtFixedRate", 4);
                Object st = m.invoke(global, plugin, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, initial, period);
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia global repeating failed, falling back: " + t);
            }
        }
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (!cancelled.get()) safe.run(); }, initial, period);
        return wrapBukkit(bt, cancelled);
    }

    @Override
    public void runAsync(@NotNull Runnable task) {
        Runnable safe = safe(task);
        if (folia) {
            try {
                Object async = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Method m = findMethod(async.getClass(), "runNow", 2);
                m.invoke(async, plugin, (Consumer<Object>) st -> safe.run());
                return;
            } catch (Throwable t) {
                LOG.warn("Folia async now failed, falling back: " + t);
            }
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, safe);
    }

    @Override
    public @NotNull ScheduledTask runAsyncLater(long delayMillis, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (delayMillis < 0) throw new IllegalArgumentException("delayMillis must not be negative: " + delayMillis);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        if (folia) {
            try {
                Object async = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Method m = findMethod(async.getClass(), "runDelayed", 4);
                Object st = m.invoke(async, plugin, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, delayMillis, TimeUnit.MILLISECONDS);
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia async delayed failed, falling back: " + t);
            }
        }
        long delayTicks = Math.max(1L, (delayMillis + 49L) / 50L);
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> { if (!cancelled.get()) safe.run(); }, delayTicks);
        return wrapBukkit(bt, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runAsyncRepeating(long initialDelayMillis, long periodMillis, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (initialDelayMillis < 0) throw new IllegalArgumentException("initialDelayMillis must not be negative: " + initialDelayMillis);
        if (periodMillis <= 0) throw new IllegalArgumentException("periodMillis must be positive: " + periodMillis);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        if (folia) {
            try {
                Object async = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Method m = findMethod(async.getClass(), "runAtFixedRate", 5);
                Object st = m.invoke(async, plugin, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, initialDelayMillis, periodMillis, TimeUnit.MILLISECONDS);
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia async repeating failed, falling back: " + t);
            }
        }
        long initial = Math.max(1L, (initialDelayMillis + 49L) / 50L);
        long period = Math.max(1L, (periodMillis + 49L) / 50L);
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> { if (!cancelled.get()) safe.run(); }, initial, period);
        return wrapBukkit(bt, cancelled);
    }

    @Override
    public boolean isMainThread() {
        if (folia) {
            try {
                return Bukkit.isGlobalTickThread();
            } catch (Throwable ignored) {}
        }
        try {
            return Bukkit.isPrimaryThread();
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public long currentTick() {
        return tick.get();
    }

    public void shutdown() {
        try { if (tickCounter != null) tickCounter.cancel(); } catch (Throwable ignored) {}
    }

    @Override
    public void runFor(@NotNull Object ownerHandle, @NotNull Runnable task) {
        Runnable safe = safe(task);
        if (ownerHandle instanceof Entity) {
            if (tryEntityExecute((Entity) ownerHandle, safe)) return;
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) {
                if (tryRegionExecute(w, loc.getBlockX() >> 4, loc.getBlockZ() >> 4, safe)) return;
            }
        }
        runGlobal(safe);
    }

    @Override
    public @NotNull ScheduledTask runForLater(@NotNull Object ownerHandle, long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long delay = Math.max(1L, delayTicks);
        if (ownerHandle instanceof Entity) {
            ScheduledTask st = tryEntityRunDelayed((Entity) ownerHandle, delay, safe, cancelled);
            if (st != null) return st;
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) {
                ScheduledTask st = tryRegionRunDelayed(w, loc.getBlockX() >> 4, loc.getBlockZ() >> 4, delay, safe, cancelled);
                if (st != null) return st;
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
            ScheduledTask st = tryEntityRunAtFixedRate((Entity) ownerHandle, initial, period, safe, cancelled);
            if (st != null) return st;
        }
        if (ownerHandle instanceof Location) {
            Location loc = (Location) ownerHandle;
            World w = loc.getWorld();
            if (w != null) {
                ScheduledTask st = tryRegionRunAtFixedRate(w, loc.getBlockX() >> 4, loc.getBlockZ() >> 4, initial, period, safe, cancelled);
                if (st != null) return st;
            }
        }
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    @Override
    public void runAt(@NotNull Object worldHandle, int blockX, int blockZ, @NotNull Runnable task) {
        Runnable safe = safe(task);
        World w = resolveWorld(worldHandle);
        if (w != null) {
            if (tryRegionExecute(w, blockX >> 4, blockZ >> 4, safe)) return;
        }
        runGlobal(safe);
    }

    @Override
    public @NotNull ScheduledTask runAtLater(@NotNull Object worldHandle, int blockX, int blockZ, long delayTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        World w = resolveWorld(worldHandle);
        if (w != null) {
            ScheduledTask st = tryRegionRunDelayed(w, blockX >> 4, blockZ >> 4, Math.max(1L, delayTicks), safe, new AtomicBoolean(false));
            if (st != null) return st;
        }
        return runGlobalLater(delayTicks, task);
    }

    @Override
    public @NotNull ScheduledTask runAtRepeating(@NotNull Object worldHandle, int blockX, int blockZ, long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        Runnable safe = safe(task);
        World w = resolveWorld(worldHandle);
        if (w != null) {
            ScheduledTask st = tryRegionRunAtFixedRate(w, blockX >> 4, blockZ >> 4, Math.max(1L, initialDelayTicks), Math.max(1L, periodTicks), safe, new AtomicBoolean(false));
            if (st != null) return st;
        }
        return runGlobalRepeating(initialDelayTicks, periodTicks, task);
    }

    @Override
    public boolean isOwnedByCurrentRegion(@NotNull Object worldHandle, int blockX, int blockZ) {
        if (folia) {
            try {
                World w = resolveWorld(worldHandle);
                if (w == null) return false;
                Method m = Bukkit.class.getMethod("isOwnedByCurrentRegion", World.class, int.class, int.class);
                Object r = m.invoke(null, w, blockX >> 4, blockZ >> 4);
                return r instanceof Boolean && ((Boolean) r).booleanValue();
            } catch (Throwable ignored) {}
        }
        return isMainThread();
    }

    private boolean tryRegionExecute(World w, int chunkX, int chunkZ, Runnable safe) {
        if (folia) {
            try {
                Object region = Bukkit.class.getMethod("getRegionScheduler").invoke(null);
                Method m = findMethod(region.getClass(), "execute", 5); // (Plugin, World, int, int, Runnable)
                m.invoke(region, plugin, w, chunkX, chunkZ, safe);
                return true;
            } catch (Throwable t) {
                LOG.warn("Folia region execute failed, falling back: " + t);
            }
        }
        Bukkit.getScheduler().runTask(plugin, safe);
        return true;
    }

    private ScheduledTask tryRegionRunDelayed(World w, int chunkX, int chunkZ, long delay, Runnable safe, AtomicBoolean cancelled) {
        if (folia) {
            try {
                Object region = Bukkit.class.getMethod("getRegionScheduler").invoke(null);
                Method m = findMethod(region.getClass(), "runDelayed", 6); // (Plugin,World,int,int,Consumer,long)
                Object st = m.invoke(region, plugin, w, chunkX, chunkZ, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, delay);
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia region delayed failed, falling back: " + t);
            }
        }
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!cancelled.get()) safe.run(); }, delay);
        return wrapBukkit(bt, cancelled);
    }

    private ScheduledTask tryRegionRunAtFixedRate(World w, int chunkX, int chunkZ, long initial, long period, Runnable safe, AtomicBoolean cancelled) {
        if (folia) {
            try {
                Object region = Bukkit.class.getMethod("getRegionScheduler").invoke(null);
                Method m = findMethod(region.getClass(), "runAtFixedRate", 7); // (Plugin,World,int,int,Consumer,long,long)
                Object st = m.invoke(region, plugin, w, chunkX, chunkZ, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, initial, period);
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia region repeating failed, falling back: " + t);
            }
        }
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (!cancelled.get()) safe.run(); }, initial, period);
        return wrapBukkit(bt, cancelled);
    }

    private boolean tryEntityExecute(Entity entity, Runnable safe) {
        if (folia) {
            try {
                Object es = entity.getClass().getMethod("getScheduler").invoke(entity);
                Method exec = es.getClass().getMethod("execute", Plugin.class, Runnable.class, Runnable.class, long.class);
                exec.invoke(es, plugin, safe, null, 1L);
                return true;
            } catch (Throwable t) {
                LOG.warn("Folia entity execute failed, falling back: " + t);
            }
        }
        Bukkit.getScheduler().runTask(plugin, safe);
        return true;
    }

    private ScheduledTask tryEntityRunDelayed(Entity entity, long delay, Runnable safe, AtomicBoolean cancelled) {
        if (folia) {
            try {
                Object es = entity.getClass().getMethod("getScheduler").invoke(entity);
                Method m = findMethod(es.getClass(), "runDelayed", 4); // (Plugin,Consumer,Runnable,long)
                Object st = m.invoke(es, plugin, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, null, delay);
                if (st == null) return null;
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia entity delayed failed, falling back: " + t);
            }
        }
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!cancelled.get()) safe.run(); }, delay);
        return wrapBukkit(bt, cancelled);
    }

    private ScheduledTask tryEntityRunAtFixedRate(Entity entity, long initial, long period, Runnable safe, AtomicBoolean cancelled) {
        if (folia) {
            try {
                Object es = entity.getClass().getMethod("getScheduler").invoke(entity);
                Method m = findMethod(es.getClass(), "runAtFixedRate", 5); // (Plugin,Consumer,Runnable,long,long)
                Object st = m.invoke(es, plugin, (Consumer<Object>) t -> { if (!cancelled.get()) safe.run(); }, null, initial, period);
                if (st == null) return null;
                return wrapFolia(st, cancelled);
            } catch (Throwable t) {
                LOG.warn("Folia entity repeating failed, falling back: " + t);
            }
        }
        org.bukkit.scheduler.BukkitTask bt = Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (!cancelled.get()) safe.run(); }, initial, period);
        return wrapBukkit(bt, cancelled);
    }

    private static World resolveWorld(Object worldHandle) {
        if (worldHandle instanceof World) return (World) worldHandle;
        if (worldHandle instanceof String) return Bukkit.getWorld((String) worldHandle);
        if (worldHandle instanceof Location) return ((Location) worldHandle).getWorld();
        return null;
    }

    private static Method findMethod(Class<?> type, String name, int paramCount) {
        for (Method m : type.getMethods()) {
            if (name.equals(m.getName()) && m.getParameterCount() == paramCount) return m;
        }
        throw new NoSuchMethodError(type.getName() + "#" + name + "/" + paramCount);
    }

    private static ScheduledTask wrapFolia(final Object st, final AtomicBoolean cancelledFlag) {
        return new ScheduledTask() {
            @Override
            public void cancel() {
                cancelledFlag.set(true);
                if (st == null) return;
                try { st.getClass().getMethod("cancel").invoke(st); } catch (Throwable ignored) {}
            }

            @Override
            public boolean isCancelled() {
                if (cancelledFlag.get()) return true;
                if (st == null) return true;
                try {
                    Object r = st.getClass().getMethod("isCancelled").invoke(st);
                    return r instanceof Boolean && ((Boolean) r).booleanValue();
                } catch (Throwable t) {
                    return cancelledFlag.get();
                }
            }
        };
    }

    private static ScheduledTask wrapBukkit(final org.bukkit.scheduler.BukkitTask task, final AtomicBoolean cancelledFlag) {
        return new ScheduledTask() {
            @Override
            public void cancel() {
                cancelledFlag.set(true);
                if (task != null) task.cancel();
            }

            @Override
            public boolean isCancelled() {
                return cancelledFlag.get() || task == null || task.isCancelled();
            }
        };
    }

    private static Runnable safe(final Runnable task) {
        return new Runnable() {
            @Override
            public void run() {
                try {
                    task.run();
                } catch (Throwable t) {
                    LOG.error("Task error", t);
                }
            }
        };
    }
}
