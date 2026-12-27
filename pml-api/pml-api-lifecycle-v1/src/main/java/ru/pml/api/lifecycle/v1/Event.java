package ru.pml.api.lifecycle.v1;

import ru.pml.api.base.Stable;

/** Базовое событие. Неотменяемо — отмена доступна только в {@link CancellableEvent}. */
@Stable
public abstract class Event {
}
