package ru.pml.api.lifecycle.v1;

import ru.pml.api.base.Stable;

/** Событие, которое слушатель может отменить; шина после отмены не вызывает остальных. */
@Stable
public abstract class CancellableEvent extends Event {

    private boolean cancelled;

    public boolean isCancelled() {
        return cancelled;
    }

    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }
}
