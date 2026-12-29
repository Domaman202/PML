package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;

/**
 * Хэндл открытого меню: обновление/закрытие.
 */
@Stable
public interface MenuHandle {
    @NotNull PlayerAudience player();

    /** Обновляет весь вид меню (перерисовка/повторное применение). */
    @AnyThread
    void update();

    /** Заменяет/ставит элемент в слот и обновляет отображение. */
    @AnyThread
    void setItem(int slot, @NotNull MenuItem item);

    /** Очищает слот. */
    @AnyThread
    void clearItem(int slot);

    /** Закрывает меню. */
    @AnyThread
    void close();

    /** Открыто ли меню ещё у игрока (по возможности платформы). */
    @AnyThread
    default boolean isOpen() { return true; }
}
