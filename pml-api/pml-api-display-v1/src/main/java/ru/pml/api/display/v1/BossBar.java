package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.Collection;

/**
 * Платформенно-независимый bossbar.
 */
public interface BossBar {

    /**
     * Текущий заголовок.
     */
    @NotNull
    Text getTitle();

    /**
     * Устанавливает заголовок.
     */
    void setTitle(@NotNull Text title);

    /**
     * Текущий прогресс в диапазоне {@code [0.0, 1.0]}.
     */
    float getProgress();

    /**
     * Устанавливает прогресс в диапазоне {@code [0.0, 1.0]}.
     */
    void setProgress(float progress);

    /**
     * Текущий цвет.
     */
    @NotNull
    BossBarColor getColor();

    /**
     * Устанавливает цвет.
     */
    void setColor(@NotNull BossBarColor color);

    /**
     * Текущий стиль.
     */
    @NotNull
    BossBarStyle getStyle();

    /**
     * Устанавливает стиль.
     */
    void setStyle(@NotNull BossBarStyle style);

    /**
     * Добавляет игрока в список зрителей.
     */
    void addViewer(@NotNull PlayerAudience player);

    /**
     * Убирает игрока из списка зрителей.
     */
    void removeViewer(@NotNull PlayerAudience player);

    /**
     * Текущие зрители (неизменяемое представление).
     */
    @NotNull
    Collection<PlayerAudience> viewers();

    /**
     * Очищает список зрителей.
     */
    void clearViewers();

    /**
     * Удаляет bossbar и освобождает связанные ресурсы.
     */
    void remove();
}
