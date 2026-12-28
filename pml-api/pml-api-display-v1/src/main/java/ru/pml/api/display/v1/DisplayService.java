package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Портируемый сервис отображения: bossbar, tablist, sidebar.
 */
@Stable
public interface DisplayService {

    /**
     * Возвращает обязательный сервис отображения.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис отображения (никогда не {@code null})
     */
    static @NotNull DisplayService of(@NotNull PlatformContext ctx) {
        return ctx.service(DisplayService.class);
    }

    /**
     * Возвращает необязательный сервис отображения.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис отображения, если он зарегистрирован
     */
    static @NotNull Optional<DisplayService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(DisplayService.class);
    }

    /**
     * Создаёт новый bossbar.
     *
     * @param title заголовок
     * @param color цвет
     * @param style стиль
     * @return новый bossbar
     */
    @NotNull
    BossBar createBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style);

    /**
     * Устанавливает header/footer tablist для игрока.
     *
     * @param player игрок
     * @param header заголовок (верхняя часть tablist)
     * @param footer футер (нижняя часть tablist)
     */
    void setTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer);

    /**
     * Устанавливает sidebar для игрока.
     *
     * @param player  игрок
     * @param sidebar модель sidebar
     */
    void setSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar);

    /**
     * Удаляет sidebar у игрока.
     *
     * @param player игрок
     */
    void removeSidebar(@NotNull PlayerAudience player);

    /**
     * Очищает header/footer tablist у игрока.
     *
     * @param player игрок
     */
    default void removeTabList(@NotNull PlayerAudience player) {
        setTabList(player, Text.empty(), Text.empty());
    }
}
