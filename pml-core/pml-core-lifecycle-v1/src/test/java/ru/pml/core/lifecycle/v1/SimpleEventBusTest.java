package ru.pml.core.lifecycle.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.lifecycle.v1.CancellableEvent;
import ru.pml.api.lifecycle.v1.Event;
import ru.pml.api.lifecycle.v1.EventPriority;
import ru.pml.api.lifecycle.v1.Subscription;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;

class SimpleEventBusTest {
    static final class E extends Event {}
    static final class C extends CancellableEvent {}

    @Test
    void unsubscribeAndOwnerCleanup() {
        SimpleEventBus bus = new SimpleEventBus();
        AtomicInteger hits = new AtomicInteger();
        Subscription sub = bus.subscribe(E.class, e -> hits.incrementAndGet());
        bus.post(new E());
        sub.unsubscribe();
        bus.post(new E());
        assertEquals(1, hits.get());

        Object owner = new Object();
        AtomicInteger owned = new AtomicInteger();
        bus.subscribe(owner, E.class, e -> owned.incrementAndGet());
        bus.post(new E());
        bus.unsubscribeAll(owner);
        bus.post(new E());
        assertEquals(1, owned.get());
    }

    @Test
    void cancellableStopsDeliveryAndPriorityOrders() {
        SimpleEventBus bus = new SimpleEventBus();
        List<String> order = new ArrayList<String>();
        bus.subscribe(C.class, EventPriority.LATE, e -> order.add("late"));
        bus.subscribe(C.class, EventPriority.EARLY, e -> {
            order.add("early");
            e.setCancelled(true);
        });
        bus.subscribe(C.class, EventPriority.NORMAL, e -> order.add("normal"));
        C event = bus.post(new C());
        assertTrue(event.isCancelled());
        assertEquals(Arrays.asList("early"), order); // EARLY runs before NORMAL/LATE, cancelled stops rest
    }
}
