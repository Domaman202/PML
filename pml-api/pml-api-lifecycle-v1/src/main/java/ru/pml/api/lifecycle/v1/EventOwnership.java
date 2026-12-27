package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.Nullable;

/**
 * Контекст владельца подписок на события (используется для авто-очистки при reload/shutdown).
 */
public final class EventOwnership {
    private static final ThreadLocal<Object> CURRENT = new ThreadLocal<Object>();

    private EventOwnership() {}

    /** Возвращает текущего владельца подписок (или {@code null}). */
    public static @Nullable Object current() {
        return CURRENT.get();
    }

    /** Устанавливает текущего владельца подписок (или {@code null}). */
    public static void setCurrent(@Nullable Object owner) {
        if (owner == null) CURRENT.remove();
        else CURRENT.set(owner);
    }
}
