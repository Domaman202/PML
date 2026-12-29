package ru.pml.api.inventory.v3;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v2.ItemStack;

/**
 * Контекстный маппер ItemStack (например с доступом к registryAccess на Fabric).
 */
public interface ItemStackMapper {
    @NotNull Object toPlatform(@NotNull ItemStack stack, @NotNull Object platformContext);
}
