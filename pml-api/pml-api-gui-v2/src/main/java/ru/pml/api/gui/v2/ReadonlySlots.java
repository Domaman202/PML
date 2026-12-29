package ru.pml.api.gui.v2;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.gui.v1.MenuRules;
import ru.pml.api.gui.v1.SlotPolicy;

/** Хелпер для readonly filler-слотов. */
public final class ReadonlySlots {
    private ReadonlySlots() {}
    public static @NotNull MenuRules readonlyExcept(@NotNull java.util.Set<Integer> interactiveSlots) {
        return MenuRules.builder()
                .allowItemMove(false)
                .allowDrag(false)
                .allowPlayerInventoryClicks(false)
                .allowShiftClick(false)
                .slotPolicy((slot, type) -> interactiveSlots.contains(Integer.valueOf(slot)))
                .build();
    }
    public static @NotNull SlotPolicy denySlots(@NotNull java.util.Set<Integer> denied) {
        return (slot, type) -> !denied.contains(Integer.valueOf(slot));
    }
}
