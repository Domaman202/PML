package ru.pml.api.lifecycle.v1;

import ru.pml.api.base.Stable;

/** Порядок вызова слушателей. {@code MONITOR} вызывается даже после отмены. */
@Stable
public enum EventPriority {
    EARLY(0),
    NORMAL(1),
    LATE(2),
    MONITOR(3);

    private final int order;

    EventPriority(int order) {
        this.order = order;
    }

    public int order() {
        return order;
    }
}
