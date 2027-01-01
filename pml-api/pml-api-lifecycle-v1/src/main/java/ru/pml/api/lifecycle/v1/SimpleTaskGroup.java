package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Простая реализация {@link TaskGroup}.
 */
final class SimpleTaskGroup implements TaskGroup {
    private final Object lock = new Object();
    private final List<AutoCloseable> resources = new ArrayList<AutoCloseable>();
    private boolean closed;

    @Override
    public <T extends Event> @NotNull Subscription listen(@NotNull EventBus bus,
                                                          @NotNull Class<T> type,
                                                          @NotNull EventPriority priority,
                                                          @NotNull EventBus.Listener<T> listener) {
        Objects.requireNonNull(bus, "bus");
        final Subscription sub = bus.subscribe(type, priority, listener);
        track(new AutoCloseable() {
            @Override
            public void close() {
                sub.unsubscribe();
            }
        });
        return sub;
    }

    @Override
    public @NotNull <T extends AutoCloseable> T track(@NotNull T closeable) {
        Objects.requireNonNull(closeable, "closeable");
        synchronized (lock) {
            if (closed) {
                closeQuietly(closeable);
                return closeable;
            }
            resources.add(closeable);
        }
        return closeable;
    }

    @Override
    public void onClose(@NotNull Runnable hook) {
        Objects.requireNonNull(hook, "hook");
        track(new AutoCloseable() {
            @Override
            public void close() {
                hook.run();
            }
        });
    }

    @Override
    public boolean isClosed() {
        synchronized (lock) {
            return closed;
        }
    }

    @Override
    public void close() {
        List<AutoCloseable> snapshot;
        synchronized (lock) {
            if (closed) return;
            closed = true;
            snapshot = new ArrayList<AutoCloseable>(resources);
            resources.clear();
        }
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            closeQuietly(snapshot.get(i));
        }
    }

    private static void closeQuietly(AutoCloseable c) {
        try {
            c.close();
        } catch (Exception ignored) {
        }
    }
}
