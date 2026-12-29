package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.gui.v1.MenuHandle;
import ru.pml.api.server.v1.PlayerAudience;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

/** Простая реализация PagedMenuHandle поверх MenuHandle. */
public final class SimplePagedMenuHandle implements PagedMenuHandle {
    public interface TickScheduler {
        /** @return cancel handle */
        @NotNull AutoCloseable scheduleRepeating(int periodTicks, @NotNull Runnable task);
    }

    private final MenuHandle delegate;
    private final AtomicInteger page = new AtomicInteger(0);
    private final AtomicInteger totalPages = new AtomicInteger(1);
    private volatile Runnable refresher;
    private volatile AutoCloseable refreshTask;
    private final TickScheduler scheduler;

    public SimplePagedMenuHandle(@NotNull MenuHandle delegate) { this(delegate, null); }
    public SimplePagedMenuHandle(@NotNull MenuHandle delegate, TickScheduler scheduler) { this.delegate = delegate; this.scheduler = scheduler; }

    @Override public @NotNull PlayerAudience player() { return delegate.player(); }
    @Override public void update() { delegate.update(); }
    @Override public void setItem(int slot, @NotNull ru.pml.api.gui.v1.MenuItem item) { delegate.setItem(slot, item); }
    @Override public void clearItem(int slot) { delegate.clearItem(slot); }
    @Override public void close() { stopRefresh(); delegate.close(); }
    @Override public boolean isOpen() { return delegate.isOpen(); }

    @Override public int page() { return page.get(); }
    @Override public int totalPages() { return totalPages.get(); }
    public void setTotalPages(int n) { totalPages.set(Math.max(1, n)); }
    @Override public void page(int page) { this.page.set(Math.max(0, Math.min(page, Math.max(0, totalPages.get()-1)))); if (refresher != null) refresher.run(); }
    @Override public void nextPage() { page(page() + 1); }
    @Override public void previousPage() { page(page() - 1); }

    public void setRefresher(@NotNull Runnable refresher) { this.refresher = refresher; }

    @Override
    public @NotNull AutoCloseable startAutoRefresh(int periodTicks, @NotNull Runnable refreshAction) {
        stopRefresh();
        final AtomicBoolean running = new AtomicBoolean(true);
        this.refresher = refreshAction;
        if (scheduler != null) {
            this.refreshTask = scheduler.scheduleRepeating(Math.max(1, periodTicks), () -> {
                if (!running.get() || !isOpen()) { running.set(false); return; }
                try { refreshAction.run(); } catch (Throwable ignored) {}
            });
        } else {
            this.refreshTask = () -> running.set(false);
        }
        final AutoCloseable task = this.refreshTask;
        return () -> { running.set(false); if (task != null) { try { task.close(); } catch (Throwable ignored) {} } if (refreshTask == task) refreshTask = null; };
    }

    public void stopRefresh() {
        AutoCloseable t = refreshTask;
        refreshTask = null;
        if (t != null) { try { t.close(); } catch (Throwable ignored) {} }
    }
}
