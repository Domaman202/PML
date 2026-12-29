package ru.pml.core.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.lifecycle.v1.CancellableEvent;
import ru.pml.api.lifecycle.v1.Event;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.EventPriority;
import ru.pml.api.lifecycle.v1.Subscription;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Iterator;
import ru.pml.api.lifecycle.v1.EventOwnership;
import ru.pml.loader.api.Logger;

/** Реализация EventBus с приоритетами и MONITOR-слушателями. */
public final class SimpleEventBus implements EventBus {

    private final Map<Class<?>, List<Entry>> listeners = new HashMap<Class<?>, List<Entry>>();
    private final Object lock = new Object();

    /** {@inheritDoc} */
    @Override
    public <T extends Event> void listen(@NotNull Class<T> type, @NotNull EventPriority priority, @NotNull Listener<T> listener) {
        subscribe(type, priority, listener);
    }

    /** {@inheritDoc} */
    @Override
    public <T extends Event> @NotNull Subscription subscribe(@NotNull Class<T> type, @NotNull EventPriority priority, @NotNull Listener<T> listener) {
        return subscribe((Object) EventOwnership.current(), type, priority, listener);
    }

    /** {@inheritDoc} */
    @Override
    public <T extends Event> @NotNull Subscription subscribe(@NotNull Object owner, @NotNull Class<T> type, @NotNull EventPriority priority, @NotNull Listener<T> listener) {
        if (type == null) throw new IllegalArgumentException("type must not be null");
        if (priority == null) throw new IllegalArgumentException("priority must not be null");
        if (listener == null) throw new IllegalArgumentException("listener must not be null");
        final Entry entry = new Entry(priority, listener, owner);
        synchronized (lock) {
            List<Entry> bucket = listeners.get(type);
            if (bucket == null) {
                bucket = new ArrayList<Entry>();
                listeners.put(type, bucket);
            }
            bucket.add(entry);
            Collections.sort(bucket, new Comparator<Entry>() {
                public int compare(Entry a, Entry b) {
                    return Integer.compare(a.priority.order(), b.priority.order());
                }
            });
        }
        return new Subscription() {
            private volatile boolean active = true;

            @Override
            public void unsubscribe() {
                if (!active) {
                    return;
                }
                synchronized (lock) {
                    if (!active) {
                        return;
                    }
                    active = false;
                    List<Entry> bucket = listeners.get(type);
                    if (bucket != null) {
                        bucket.remove(entry);
                        if (bucket.isEmpty()) {
                            listeners.remove(type);
                        }
                    }
                }
            }
        };
    }

    /** {@inheritDoc} */
    @Override
    public void unsubscribeAll(@NotNull Object owner) {
        if (owner == null) return;
        synchronized (lock) {
            Iterator<Map.Entry<Class<?>, List<Entry>>> it = listeners.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Class<?>, List<Entry>> e = it.next();
                List<Entry> bucket = e.getValue();
                for (int i = bucket.size() - 1; i >= 0; i--) {
                    if (owner.equals(bucket.get(i).owner)) {
                        bucket.remove(i);
                    }
                }
                if (bucket.isEmpty()) it.remove();
            }
        }
    }

    /** {@inheritDoc} */
    @Override
    public <T extends Event> void unlisten(@NotNull Class<T> type, @NotNull Listener<T> listener) {
        if (type == null || listener == null) {
            return;
        }
        synchronized (lock) {
            List<Entry> bucket = listeners.get(type);
            if (bucket != null) {
                for (int i = bucket.size() - 1; i >= 0; i--) {
                    if (bucket.get(i).listener == listener) {
                        bucket.remove(i);
                    }
                }
                if (bucket.isEmpty()) {
                    listeners.remove(type);
                }
            }
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clear() {
        synchronized (lock) {
            listeners.clear();
        }
    }

    /**
     * Слушатели вызываются в потоке вызова: сама шина потокобезопасна, но состояние
     * внутри слушателя — нет. На Folia адаптер обязан публиковать событие через
     * соответствующий region/global планировщик.
     */
    @SuppressWarnings("unchecked")
    @Override
    public <T extends Event> @NotNull T post(@NotNull T event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null");
        }
        List<Entry> snapshot;
        synchronized (lock) {
            List<Entry> bucket = listeners.get(event.getClass());
            snapshot = new ArrayList<Entry>();
            if (bucket != null) {
                snapshot.addAll(bucket);
            }
        }

        boolean stopped = false;
        for (Entry entry : snapshot) {
            if (stopped && entry.priority != EventPriority.MONITOR) {
                continue;
            }
            try {
                ((Listener<T>) entry.listener).on(event);
            } catch (Throwable t) {
                try {
                    Logger.get("EVENTBUS").error("Event listener failed for " + event.getClass().getName(), t);
                } catch (Throwable ignored) {
                    // no-op
                }
            }
            if (event instanceof CancellableEvent && ((CancellableEvent) event).isCancelled()) {
                stopped = true;
            }
        }
        return event;
    }

    private static final class Entry {
        private final EventPriority priority;
        private final Listener<?> listener;
        private final Object owner;

        private Entry(EventPriority priority, Listener<?> listener, Object owner) {
            this.priority = priority;
            this.listener = listener;
            this.owner = owner;
        }
    }
}
