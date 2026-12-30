package ru.pml.api.capability.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/**
 * Минимальный переносимый fluid storage (абстрактные units + id жидкости).
 */
@Stable
public interface FluidStorage {
    /** @return id жидкости (Identifier string) или пустая строка, если пусто. */
    @NotNull String fluidId();
    /** @return текущее количество. */
    long amount();
    /** @return максимальная ёмкость. */
    long capacity();
    /**
     * Вставляет жидкость.
     * @param fluidId id жидкости
     * @param maxAmount максимум
     * @param simulate если true, состояние не меняется
     * @return сколько было (или было бы) принято
     */
    long insert(@NotNull String fluidId, long maxAmount, boolean simulate);
    /**
     * Извлекает жидкость.
     * @param maxAmount максимум
     * @param simulate если true, состояние не меняется
     * @return сколько было (или было бы) извлечено
     */
    long extract(long maxAmount, boolean simulate);
}
