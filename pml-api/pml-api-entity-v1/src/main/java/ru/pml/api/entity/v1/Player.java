package ru.pml.api.entity.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.item.v1.EquipmentSlot;
import ru.pml.api.server.v1.PlayerAudience;

import java.util.Optional;

/**
 * Переносимое представление игрока.
 *
 * <p>Расширяет {@link PlayerAudience} для совместимости с существующим server API.</p>
 */
@Stable
public interface Player extends LivingEntity, PlayerAudience {

    /** {@inheritDoc} */
    @Override
    @AnyThread
    @NotNull java.util.Optional<ru.pml.api.server.v1.Position> position();

    /** {@inheritDoc} */
    @Override
    @AnyThread
    boolean teleport(@NotNull ru.pml.api.server.v1.Position position);

    /** {@inheritDoc} */
    @Override
    @AnyThread
    @NotNull Object handle();

    /** @return игровой режим (best-effort). */
    @AnyThread
    @NotNull GameMode gameMode();

    /** Устанавливает игровой режим (best-effort). */
    @AnyThread
    void gameMode(@NotNull GameMode mode);

    /** @return уровень еды (0..20, best-effort). */
    @AnyThread
    int foodLevel();

    /** Устанавливает уровень еды (best-effort). */
    @AnyThread
    void foodLevel(int value);

    /** @return насыщение (best-effort). */
    @AnyThread
    float saturation();

    /** Устанавливает насыщение (best-effort). */
    @AnyThread
    void saturation(float value);

    /** @return уровень опыта (best-effort). */
    @AnyThread
    int experienceLevel();

    /** Устанавливает уровень опыта (best-effort). */
    @AnyThread
    void experienceLevel(int value);

    /** Выдаёт переносимый стак в инвентарь игрока. @return true если удалось (best-effort). */
    @AnyThread
    boolean giveItem(@NotNull ItemStack stack);

    /** Возвращает предмет в слоте экипировки (best-effort). */
    @AnyThread
    @NotNull Optional<ItemStack> getEquipment(@NotNull EquipmentSlot slot);

    /** Устанавливает предмет в слот экипировки (best-effort). */
    @AnyThread
    void setEquipment(@NotNull EquipmentSlot slot, ItemStack stack);

    /** Открывает/обновляет инвентарь после изменений (best-effort). */
    @AnyThread
    default void syncInventory() {
        // no-op
    }
}
