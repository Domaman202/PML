package ru.pml.core.inventory.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v1.InventoryService;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.inventory.v1.PlayerInventory;
import ru.pml.api.server.v1.PlayerAudience;

import java.util.Objects;
import java.util.Optional;

/**
 * Базовая реализация {@link InventoryService}.
 */
public abstract class AbstractInventoryService implements InventoryService {

    @Override
    public boolean give(@NotNull PlayerAudience player, @NotNull ItemStack stack) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(stack, "stack");
        Optional<PlayerInventory> inv = inventory(player);
        return inv.isPresent() && inv.get().add(stack);
    }
}
