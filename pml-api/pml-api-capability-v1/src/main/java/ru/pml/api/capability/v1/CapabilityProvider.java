package ru.pml.api.capability.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

import java.util.Optional;

/**
 * Провайдер capability для цели (block/entity/item/player/произвольный объект).
 */
@Stable
public interface CapabilityProvider {
    /**
     * Пытается предоставить capability для цели.
     *
     * @param capability запрошенная capability
     * @param target цель (platform handle или переносимый объект)
     * @param side сторона/контекст (может быть null; например direction)
     * @return capability если поддерживается, иначе {@link Optional#empty()}
     */
    <T> @NotNull Optional<T> getCapability(@NotNull Capability<T> capability, @NotNull Object target, @Nullable Object side);
}
