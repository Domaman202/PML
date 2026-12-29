package ru.pml.api.inventory.v2;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Сервис инвентарей (v2).
 */
@Stable
public interface InventoryService {
    static @NotNull InventoryService of(@NotNull PlatformContext ctx) { return ctx.service(InventoryService.class); }
    static @NotNull Optional<InventoryService> optional(@NotNull PlatformContext ctx) { return ctx.optionalService(InventoryService.class); }

    /** Открыть переносимый доступ к инвентарю игрока. */
    @AnyThread @NotNull Optional<PlayerInventory> inventory(@NotNull PlayerAudience player);

    /** Быстро выдать предмет игроку. */
    @AnyThread default boolean give(@NotNull PlayerAudience player, @NotNull ItemStack stack) {
        Optional<PlayerInventory> inv = inventory(player);
        return inv.isPresent() && inv.get().add(stack);
    }
}
