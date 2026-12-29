package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Правила поведения меню (перенос/shift-click/клики по инвентарю игрока).
 */
@Stable
public final class MenuRules {
    private final boolean allowPlayerInventoryClicks;
    private final boolean allowShiftClick;
    private final boolean allowItemMove;
    private final boolean allowDrag;
    private final Set<Integer> allowedSlots;
    private final SlotPolicy slotPolicy;

    private MenuRules(Builder b) {
        this.allowPlayerInventoryClicks = b.allowPlayerInventoryClicks;
        this.allowShiftClick = b.allowShiftClick;
        this.allowItemMove = b.allowItemMove;
        this.allowDrag = b.allowDrag;
        this.allowedSlots = Collections.unmodifiableSet(new LinkedHashSet<Integer>(b.allowedSlots));
        this.slotPolicy = b.slotPolicy;
    }

    public static @NotNull Builder builder() { return new Builder(); }
    /** По умолчанию: ничего нельзя переносить/двигать. */
    public static @NotNull MenuRules denyAll() { return builder().build(); }

    public boolean allowPlayerInventoryClicks() { return allowPlayerInventoryClicks; }
    public boolean allowShiftClick() { return allowShiftClick; }
    public boolean allowItemMove() { return allowItemMove; }
    public boolean allowDrag() { return allowDrag; }
    /** Если не пусто — только эти слоты верхнего инвентаря считаются интерактивными. */
    public @NotNull Set<Integer> allowedSlots() { return allowedSlots; }
    public @NotNull SlotPolicy slotPolicy() { return slotPolicy == null ? SlotPolicy.allowAll() : slotPolicy; }

    public static final class Builder {
        private boolean allowPlayerInventoryClicks;
        private boolean allowShiftClick;
        private boolean allowItemMove;
        private boolean allowDrag;
        private final Set<Integer> allowedSlots = new LinkedHashSet<Integer>();
        private SlotPolicy slotPolicy = SlotPolicy.allowAll();

        public @NotNull Builder allowPlayerInventoryClicks(boolean v) { this.allowPlayerInventoryClicks = v; return this; }
        public @NotNull Builder allowShiftClick(boolean v) { this.allowShiftClick = v; return this; }
        public @NotNull Builder allowItemMove(boolean v) { this.allowItemMove = v; return this; }
        public @NotNull Builder allowDrag(boolean v) { this.allowDrag = v; return this; }
        /** Разрешить интерактивность только для указанных слотов. */
        public @NotNull Builder allowSlot(int slot) { this.allowedSlots.add(Integer.valueOf(slot)); return this; }
        public @NotNull Builder slotPolicy(@NotNull SlotPolicy policy) { this.slotPolicy = policy; return this; }
        public @NotNull MenuRules build() { return new MenuRules(this); }
    }
}
