package ru.pml.api.inventory.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v1.ItemStack;

/**
 * Контекстный маппер ItemStack (например с доступом к registryAccess на Fabric).
 */
public interface ItemStackMapper {
    @NotNull Object toPlatform(@NotNull ItemStack stack, @NotNull Object platformContext);
}
