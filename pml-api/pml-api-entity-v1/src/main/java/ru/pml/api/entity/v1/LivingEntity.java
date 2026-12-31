package ru.pml.api.entity.v1;

import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

/**
 * Переносимое представление живой сущности.
 */
@Stable
public interface LivingEntity extends Entity {
    /** @return текущее здоровье (best-effort). */
    @AnyThread
    double health();

    /** @return максимальное здоровье (best-effort). */
    @AnyThread
    double maxHealth();

    /** Устанавливает здоровье (best-effort, clamp на стороне адаптера). */
    @AnyThread
    void health(double value);

    /** Наносит урон. */
    @AnyThread
    void damage(double amount);

    /** Лечит сущность. */
    @AnyThread
    void heal(double amount);

    /** @return true если сущность мертва. */
    @AnyThread
    boolean isDead();
}
