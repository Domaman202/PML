package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Переносимый сервис GUI-меню (инвентарей).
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
     * Открывает меню игроку.
     * @return {@code true}, если меню было открыто
     */
    @AnyThread
    boolean open(@NotNull PlayerAudience player, @NotNull Menu menu);

    /**
     * Открывает меню и возвращает хэндл для обновления.
     * По умолчанию делегирует в {@link #open(PlayerAudience, Menu)}.
     */
    @AnyThread
    default @NotNull Optional<MenuHandle> openMenu(@NotNull PlayerAudience player, @NotNull Menu menu) {
        boolean ok = open(player, menu);
        return ok ? Optional.of(new SimpleMenuHandle(player, menu, this)) : Optional.<MenuHandle>empty();
    }

    /** Закрывает текущее меню (если поддерживается платформой). */
    @AnyThread
    default void close(@NotNull PlayerAudience player) {
        player.closeInventory();
    }
}
