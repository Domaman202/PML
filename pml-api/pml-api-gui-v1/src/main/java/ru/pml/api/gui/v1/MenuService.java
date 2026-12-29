package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Переносимый сервис GUI-меню (инвентарей).
 *
 * <p>Контракт: {@link #openMenu(PlayerAudience, Menu)} может вернуть handle до фактического открытия
 * на платформах с thread-scheduler ограничениями (например Folia). Для логики "после открытия"
 * используйте {@link Menu.Builder#onOpen(java.util.function.Consumer)} или {@link #openMenuAsync(PlayerAudience, Menu)}.</p>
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

    /**
     * Асинхронное открытие меню. На платформах со strict scheduler (Folia) future завершается
     * после фактического открытия; на остальных может завершиться сразу.
     */
    @AnyThread
    default @NotNull CompletableFuture<Optional<MenuHandle>> openMenuAsync(@NotNull PlayerAudience player, @NotNull Menu menu) {
        return CompletableFuture.completedFuture(openMenu(player, menu));
    }

    /** Закрывает текущее меню (если поддерживается платформой). */
    @AnyThread
    default void close(@NotNull PlayerAudience player) {
        player.closeInventory();
    }
}
