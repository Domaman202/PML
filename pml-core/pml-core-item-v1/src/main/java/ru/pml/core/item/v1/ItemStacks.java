package ru.pml.core.item.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v1.ItemStack;

/**
 * Утилиты для переносимых {@link ItemStack}.
 */
public final class ItemStacks {
    private ItemStacks() {}

    /** @return безопасное количество (пустой стак => 0). */
    public static int safeCount(ItemStack stack) {
        return stack == null ? 0 : Math.max(0, stack.count());
    }

    /** @return копия стака с новым количеством. */
    public static @NotNull ItemStack copyWithCount(@NotNull ItemStack stack, int count) {
        return stack.withCount(count);
    }
}
