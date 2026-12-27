package ru.pml.core.scheduler.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.scheduler.v1.ScheduledTask;
import ru.pml.api.scheduler.v1.Scheduler;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Простой платформенно-независимый планировщик.
 *
 * <p>Глобальные задачи выполняются в выделенном однопоточном исполнителе. Асинхронные задачи
 * выполняются в выделенном планирующем исполнителе. Периодическая задача тика увеличивает
 * {@link #currentTick()} (по умолчанию 50 мс на тик). Эта реализация подходит как резервный/стандартный
 * вариант, когда платформа не предоставляет нативный планировщик.</p>
 */
public class SimpleScheduler implements Scheduler {

    private final ScheduledExecutorService globalExecutor;
    private final ScheduledExecutorService asyncExecutor;
    private final Thread globalThreadHolder;
    private final AtomicLong tick = new AtomicLong(0L);
    private final ScheduledTask tickTask;
    private final long tickPeriodMillis;

    public SimpleScheduler() {
        this(50L);
    }

    public SimpleScheduler(long tickPeriodMillis) {
        if (tickPeriodMillis <= 0) {
            throw new IllegalArgumentException("tickPeriodMillis must be positive: " + tickPeriodMillis);
        }
        this.tickPeriodMillis = tickPeriodMillis;
        this.globalExecutor = Executors.newSingleThreadScheduledExecutor(new NamedThreadFactory("pml-global-scheduler"));
        this.asyncExecutor = Executors.newScheduledThreadPool(2, new NamedThreadFactory("pml-async-scheduler"));
        this.globalThreadHolder = captureGlobalThread();
        this.tickTask = scheduleTickLoop();
    }

    private Thread captureGlobalThread() {
        try {
            final java.util.concurrent.atomic.AtomicReference<Thread> ref = new java.util.concurrent.atomic.AtomicReference<Thread>();
            globalExecutor.submit(new Runnable() {
                @Override
                public void run() {
                    ref.set(Thread.currentThread());
                }
            }).get(5, TimeUnit.SECONDS);
            Thread t = ref.get();
            if (t != null) return t;
        } catch (Throwable ignored) {
            // fall through
        }
        // Fallback: unknown; isMainThread() will return false unless matched by name.
        return null;
    }

    private ScheduledTask scheduleTickLoop() {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        final java.util.concurrent.ScheduledFuture<?> future = globalExecutor.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) {
                    tick.incrementAndGet();
                }
            }
        }, tickPeriodMillis, tickPeriodMillis, TimeUnit.MILLISECONDS);
        return new FutureScheduledTask(future, cancelled);
    }

    @Override
    public void runGlobal(@NotNull Runnable task) {
        final Runnable safe = safe(task);
        globalExecutor.execute(safe);
    }

    @Override
    public @NotNull ScheduledTask runGlobalLater(long delayTicks, @NotNull Runnable task) {
        final Runnable safe = safe(task);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long delayMs = ticksToMillis(delayTicks);
        java.util.concurrent.ScheduledFuture<?> future = globalExecutor.schedule(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) {
                    safe.run();
                }
            }
        }, delayMs, TimeUnit.MILLISECONDS);
        return new FutureScheduledTask(future, cancelled);
    }

    @Override
    public @NotNull ScheduledTask runGlobalRepeating(long initialDelayTicks, long periodTicks, @NotNull Runnable task) {
        final Runnable safe = safe(task);
        validatePeriod(periodTicks);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        long initialMs = ticksToMillis(initialDelayTicks);
        long periodMs = ticksToMillis(periodTicks);
        java.util.concurrent.ScheduledFuture<?> future = globalExecutor.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) {
                    safe.run();
                }
            }
        }, initialMs, Math.max(1L, periodMs), TimeUnit.MILLISECONDS);
        return new FutureScheduledTask(future, cancelled);
    }

    @Override
    public void runAsync(@NotNull Runnable task) {
        final Runnable safe = safe(task);
        asyncExecutor.execute(safe);
    }

    @Override
    public @NotNull ScheduledTask runAsyncLater(long delayMillis, @NotNull Runnable task) {
        final Runnable safe = safe(task);
        if (delayMillis < 0) throw new IllegalArgumentException("delayMillis must not be negative: " + delayMillis);
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        java.util.concurrent.ScheduledFuture<?> future = asyncExecutor.schedule(new Runnable() {
            @Override
            public void run() {
                if (!cancelled.get()) {
                    safe.run();
                }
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
                if (!cancelled.get()) {
                    safe.run();
                }
            }
        }, initialDelayMillis, periodMillis, TimeUnit.MILLISECONDS);
        return new FutureScheduledTask(future, cancelled);
    }

    @Override
    public boolean isMainThread() {
        Thread t = this.globalThreadHolder;
        return t != null && Thread.currentThread() == t;
    }

    @Override
    public long currentTick() {
        return tick.get();
    }

    /**
     * Останавливает исполнители планировщика. Ожидающие задачи могут не выполниться.
     */
    public void shutdown() {
        try {
            tickTask.cancel();
        } catch (Throwable ignored) {
            // no-op
        }
        shutdownExecutor(globalExecutor);
        shutdownExecutor(asyncExecutor);
    }

    /** @return период тика в миллисекундах */
    public long tickPeriodMillis() {
        return tickPeriodMillis;
    }

    protected long ticksToMillis(long ticks) {
        if (ticks <= 0) return 0L;
        long ms = ticks * tickPeriodMillis;
        if (ms < 0) return Long.MAX_VALUE; // overflow guard
        return ms;
    }

    protected static void validatePeriod(long periodTicks) {
        if (periodTicks <= 0) {
            throw new IllegalArgumentException("periodTicks must be positive: " + periodTicks);
        }
    }

    protected static @NotNull Runnable safe(@NotNull Runnable task) {
        Objects.requireNonNull(task, "task");
        final Runnable t = task;
        return new Runnable() {
            @Override
            public void run() {
                try {
                    t.run();
                } catch (Throwable ex) {
                    System.err.println("[PML] SimpleScheduler task failed: " + ex);
                    ex.printStackTrace(System.err);
                }
            }
        };
    }

    private static void shutdownExecutor(ScheduledExecutorService executor) {
        try {
            executor.shutdownNow();
        } catch (Throwable ignored) {
            // no-op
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

        @Override
        public String toString() {
            return "ScheduledTask{cancelled=" + isCancelled() + "}";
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
