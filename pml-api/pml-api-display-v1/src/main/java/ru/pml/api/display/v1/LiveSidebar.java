package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.Collection;
import java.util.List;

/**
 * Мутабельный sidebar-handle для одного игрока.
 *
 * <p>Изменения применяются сразу (или при {@link #apply()}, в зависимости от реализации).
 * Реализации должны быть безопасны для повторных вызовов после {@link #remove()} (no-op).</p>
 */
@Stable
public interface LiveSidebar {

    /** Текущий заголовок. */
    @NotNull Text title();

    /** Устанавливает заголовок. */
    void setTitle(@NotNull Text title);

    /** Текущие строки (сверху вниз). */
    @NotNull List<Text> lines();

    /** Заменяет строку по индексу (0-based сверху вниз). */
    void setLine(int index, @NotNull Text line);

    /** Добавляет строку в конец. */
    void addLine(@NotNull Text line);

    /** Удаляет строку по индексу (0-based). */
    void removeLine(int index);

    /** Очищает все строки. */
    void clearLines();

    /** Заменяет все строки. */
    void setLines(@NotNull Collection<? extends Text> lines);

    /** Применяет накопленные изменения (для реализаций с batching; по умолчанию может быть no-op). */
    default void apply() {
        // no-op
    }

    /** Снимает sidebar с игрока. */
    void remove();

    /** @return {@code true}, если sidebar уже снят */
    boolean isRemoved();

    /** Возвращает immutable snapshot текущего состояния. */
    default @NotNull Sidebar snapshot() {
        return Sidebar.of(title(), lines());
    }
}
