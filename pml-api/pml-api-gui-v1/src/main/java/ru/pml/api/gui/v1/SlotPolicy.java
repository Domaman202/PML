package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/** Правило для конкретного слота GUI. */
@Stable
@FunctionalInterface
public interface SlotPolicy {
    /** @return true если действие разрешено для слота. */
    boolean allow(int slot, @NotNull MenuClick.ClickType type);

    static @NotNull SlotPolicy allowAll() { return (slot, type) -> true; }
    static @NotNull SlotPolicy denyAll() { return (slot, type) -> false; }
}
