package ru.pml.core.lifecycle.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.lifecycle.v1.Event;
import ru.pml.api.lifecycle.v1.Subscription;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SimpleEventBusTest {
    static final class E extends Event {}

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
}
