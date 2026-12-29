package ru.pml.api.inventory.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

import java.util.List;
import java.util.Optional;

/**
 * Переносимый доступ к инвентарю игрока.
 */
@Stable
public interface PlayerInventory {
    /** Размер инвентаря (слотов). */
    @AnyThread int size();

    /** Получить предмет в слоте. */
    @AnyThread @NotNull Optional<ItemStack> get(int slot);

    /** Установить предмет в слот (null/empty semantics через Optional.empty() у вызывающего; здесь используем null как clear). */
    @AnyThread void set(int slot, ItemStack stack);

    /** Очистить слот. */
    @AnyThread default void clear(int slot) { set(slot, null); }

    /** Добавить предмет (best-effort). @return true если хотя бы часть была выдана. */
    @AnyThread boolean add(@NotNull ItemStack stack);

    /** Снимок содержимого. */
    @AnyThread @NotNull List<Optional<ItemStack>> contents();
}
