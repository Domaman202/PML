package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Portable menu GUI service.
 */
@Stable
public interface MenuService {

    static @NotNull MenuService of(@NotNull PlatformContext ctx) {
        return ctx.service(MenuService.class);
    }

    static @NotNull Optional<MenuService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(MenuService.class);
    }

    /**
     * Opens a menu for a player.
     * @return true if menu was opened
     */
    @AnyThread
    boolean open(@NotNull PlayerAudience player, @NotNull Menu menu);

    /** Closes currently open menu (if supported). */
    @AnyThread
    default void close(@NotNull PlayerAudience player) {
        player.closeInventory();
    }
}
