package ru.pml.adapter.loader.fabric.mc_26_1_2;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.scheduler.v1.ScheduledTask;
import ru.pml.api.scheduler.v1.Scheduler;

import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Реализация переносимого API {@link Scheduler} для Fabric.
 *
 * <p>Глобальные задачи выполняются в потоке тика сервера (через хук события тика Fabric).
 * Асинхронные задачи используют выделенный исполнитель.</p>
 */
public final class FabricSchedulerService implements Scheduler {
    private static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("SCHEDULER/FABRIC");

    private final Queue<Runnable> globalQueue = new ConcurrentLinkedQueue<Runnable>();
    private final Queue<TickTask> tickTasks = new ConcurrentLinkedQueue<TickTask>();
    private final ScheduledExecutorService asyncExecutor = Executors.newScheduledThreadPool(2, new NamedThreadFactory("pml-async-scheduler"));
    private final AtomicLong tick = new AtomicLong(0L);
    private volatile Thread serverThread;

    @Override
    public void runGlobal(@NotNull Runnable task) {
        globalQueue.add(safe(task));
    }

    @Override
    public @NotNull ScheduledTask runGlobalLater(long delayTicks, @NotNull Runnable task) {
        final Runnable safe = safe(task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long due = tick.get() + Math.max(1L, delayTicks);
        TickTask tt = new TickTask(safe, cancelled, due, 0L);
        tickTasks.add(tt);
        return tt;
    }

    @Override
    public @NotNull ScheduledTask runGlobalRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        final Runnable safe = safe(task);
        if (periodTicks <= 0) throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long due = tick.get() + Math.max(1L, initialDelayTicks);
        TickTask tt = new TickTask(safe, cancelled, due, Math.max(1L, periodTicks));
        tickTasks.add(tt);
        return tt;
    }

    @Override
    public void runAsync(@NotNull Runnable task) {
        asyncExecutor.execute(safe(task));
    }

    @Override
    public @NotNull ScheduledTask runAsyncLater(long delayMillis, @NotNull Runnable task) {
        final Runnable safe = safe(task);
        if (delayMillis < 0) throw new IllegalArgumentException("delayMillis must not be negative: " + delayMillis);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        java.util.concurrent.ScheduledFuture<?> future = asyncExecutor.schedule(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) safe.run();
            }
        }, delayMillis, TimeUnit.MILLISECONDS);
        return new FutureScheduledTask(future, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runAsyncRepeating(long initialDelayMillis, long periodMillis, @NotNull Runnable task) {
        final Runnable safe = safe(task);
        if (initialDelayMillis < 0) throw new IllegalArgumentException("initialDelayMillis must not be negative: " + initialDelayMillis);
        if (periodMillis <= 0) throw new IllegalArgumentException("periodMillis must be positive: " + periodMillis);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        java.util.concurrent.ScheduledFuture<?> future = asyncExecutor.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) safe.run();
            }
        }, initialDelayMillis, periodMillis, TimeUnit.MILLISECONDS);
        return new FutureScheduledTask(future, cancelled);
    }

    @Override
    public void runAt(@NotNull String worldName, int blockX, int blockZ, @NotNull Runnable task) {
        // Fabric server is single-threaded: region context == main thread.
        runGlobal(task);
    }

    @Override
    public boolean isMainThread() {
        Thread t = serverThread;
        return t != null && Thread.currentThread() == t;
    }

    @Override
    public long currentTick() {
        return tick.get();
    }

    /**
     * Вызывается из тика сервера Fabric (поток сервера).
     */
    public void onServerTick() {
        this.serverThread = Thread.currentThread();
        long now = tick.incrementAndGet();
        drainGlobalQueue();
        runDueTickTasks(now);
    }

    public void shutdown() {
        tickTasks.clear();
        globalQueue.clear();
        try {
            asyncExecutor.shutdownNow();
        } catch (Throwable ignored) {
            // no-op
        }
    }

    private void drainGlobalQueue() {
        Runnable r;
        int guard = 0;
        while ((r = globalQueue.poll()) != null) {
            try {
                r.run();
            } catch (Throwable t) {
                LOG.warn("FabricScheduler global task failed: " + t);
                LOG.error("Exception", t);
            }
            if (++guard > 100000) break; // safety guard
        }
    }

    private void runDueTickTasks(long now) {
        // Snapshot-like iteration; tasks re-add themselves if repeating.
        java.util.List<TickTask> due = new java.util.ArrayList<TickTask>();
        java.util.List<TickTask> keep = new java.util.ArrayList<TickTask>();
        TickTask t;
        while ((t = tickTasks.poll()) != null) {
            if (t.isCancelled()) continue;
            if (t.dueTick <= now) due.add(t);
            else keep.add(t);
        }
        for (TickTask k : keep) tickTasks.add(k);
        for (TickTask d : due) {
            if (d.isCancelled()) continue;
            try {
                d.task.run();
            } catch (Throwable ex) {
                LOG.warn("FabricScheduler tick task failed: " + ex);
                LOG.error("Exception", ex);
            }
            if (!d.isCancelled() && d.periodTicks > 0L) {
                d.dueTick = now + d.periodTicks;
                tickTasks.add(d);
            }
        }
    }

    private static @NotNull Runnable safe(@NotNull Runnable task) {
        Objects.requireNonNull(task, "task");
        final Runnable r = task;
        return new Runnable() {
            @Override
            public void run() {
                try {
                    r.run();
                } catch (Throwable t) {
                    LOG.warn("FabricScheduler task failed: " + t);
                    LOG.error("Exception", t);
                }
            }
        };
    }

    private static final class TickTask implements ScheduledTask {
        private final Runnable task;
        private final AtomicBoolean cancelled;
        private volatile long dueTick;
        private final long periodTicks;

        private TickTask(Runnable task, AtomicBoolean cancelled, long dueTick, long periodTicks) {
            this.task = task;
            this.cancelled = cancelled;
            this.dueTick = dueTick;
            this.periodTicks = periodTicks;
        }

        @Override
        public void cancel() {
            cancelled.set(true);
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }

    private static final class FutureScheduledTask implements ScheduledTask {
        private final java.util.concurrent.ScheduledFuture<?> future;
        private final AtomicBoolean cancelled;

        private FutureScheduledTask(java.util.concurrent.ScheduledFuture<?> future, AtomicBoolean cancelled) {
            this.future = future;
            this.cancelled = cancelled;
        }

        @Override
        public void cancel() {
            cancelled.set(true);
            try {
                future.cancel(false);
            } catch (Throwable ignored) {
                // no-op
            }
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get() || future.isCancelled() || future.isDone();
        }
    }

    private static final class NamedThreadFactory implements ThreadFactory {
        private final String name;
        private final AtomicLong seq = new AtomicLong(1L);

        private NamedThreadFactory(String name) {
            this.name = name;
        }

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, name + "-" + seq.getAndIncrement());
            t.setDaemon(true);
            return t;
        }
    }
}
