package ru.pml.api.capability.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/**
 * Переносимый item handler (без привязки к MC ItemStack типу).
 */
@Stable
public interface ItemHandler {
    /** @return количество слотов. */
    int slots();
    /** Возвращает снимок/представление слота; null = пусто. */
    Object getStack(int slot);
    /** Устанавливает слот; null = пусто. */
    void setStack(int slot, Object stack);
    /**
     * Пытается вставить.
     * @return остаток (null = всё вставлено)
     */
    Object insert(int slot, @NotNull Object stack, boolean simulate);
    /**
     * Пытается извлечь до amount.
     * @return извлечённый стек (null = ничего)
     */
    Object extract(int slot, int amount, boolean simulate);
}
