package ru.pml.api.capability.v1;

import ru.pml.api.base.Stable;

/**
 * Переносимое хранилище энергии (абстрактные units).
 */
@Stable
public interface EnergyStorage {
    /** @return текущее количество энергии. */
    long amount();
    /** @return максимальная ёмкость. */
    long capacity();
    /**
     * Вставляет энергию.
     * @param maxAmount максимум для вставки
     * @param simulate если true, состояние не меняется
     * @return сколько было (или было бы) принято
     */
    long insert(long maxAmount, boolean simulate);
    /**
     * Извлекает энергию.
     * @param maxAmount максимум для извлечения
     * @param simulate если true, состояние не меняется
     * @return сколько было (или было бы) извлечено
     */
    long extract(long maxAmount, boolean simulate);
    /** @return можно ли вставлять энергию. */
    default boolean canInsert() { return true; }
    /** @return можно ли извлекать энергию. */
    default boolean canExtract() { return true; }
}
