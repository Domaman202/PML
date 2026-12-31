package ru.pml.core.inventory.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.inventory.v1.PlayerInventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Утилиты для работы со снимками инвентаря.
 */
public final class InventorySnapshots {
    private InventorySnapshots() {}

    /** Создаёт неизменяемую копию снимка содержимого. */
    public static @NotNull List<Optional<ItemStack>> copy(@NotNull PlayerInventory inventory) {
        List<Optional<ItemStack>> src = inventory.contents();
        if (src == null || src.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableList(new ArrayList<Optional<ItemStack>>(src));
    }

    /** Считает количество непустых слотов в снимке. */
    public static int nonEmptyCount(@NotNull List<Optional<ItemStack>> contents) {
        int n = 0;
        for (Optional<ItemStack> s : contents) {
            if (s != null && s.isPresent()) n++;
        }
        return n;
    }
}
