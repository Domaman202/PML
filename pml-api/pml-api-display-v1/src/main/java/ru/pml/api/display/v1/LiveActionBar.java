package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

/**
 * Мутабельный actionbar-handle для одного игрока.
 *
 * <p>Action bar в Minecraft эфемерен, поэтому handle хранит последнее значение и
 * позволяет повторно/явно обновлять его.</p>
 */
@Stable
public interface LiveActionBar {

    /** Текущий текст. */
    @NotNull Text text();

    /** Устанавливает и отправляет текст action bar. */
    void setText(@NotNull Text text);

    /** Очищает action bar. */
    void clear();

    /** Очищает action bar и помечает handle удалённым. */
    void remove();

    /** @return {@code true}, если handle удалён */
    boolean isRemoved();
}
