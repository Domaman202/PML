package ru.pml.core.inventory.v1;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.inventory.v1.PlayerInventory;
import ru.pml.api.base.Identifier;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class InventorySnapshotsTest {
    static final class FakeInv implements PlayerInventory {
        private final List<Optional<ItemStack>> slots;
        FakeInv(Optional<ItemStack>... slots) { this.slots = Arrays.asList(slots); }
        @Override public int size() { return slots.size(); }
        @Override public @NotNull Optional<ItemStack> get(int slot) { return slots.get(slot); }
        @Override public void set(int slot, ItemStack stack) { }
        @Override public boolean add(@NotNull ItemStack stack) { return false; }
        @Override public @NotNull List<Optional<ItemStack>> contents() { return slots; }
    }

    @Test
    void copiesAndCounts() {
        FakeInv inv = new FakeInv(Optional.of(ItemStack.of(Identifier.mc("stone"), 1)), Optional.empty(), Optional.of(ItemStack.of(Identifier.mc("dirt"), 2)));
        List<Optional<ItemStack>> snap = InventorySnapshots.copy(inv);
        assertEquals(3, snap.size());
        assertEquals(2, InventorySnapshots.nonEmptyCount(snap));
        assertThrows(UnsupportedOperationException.class, () -> snap.add(Optional.empty()));
    }
}
