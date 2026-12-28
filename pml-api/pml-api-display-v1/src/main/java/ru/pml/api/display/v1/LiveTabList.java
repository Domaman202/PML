package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

/**
 * Мутабельный tablist-handle (header/footer) для одного игрока.
 */
@Stable
public interface LiveTabList {

    @NotNull Text header();

    @NotNull Text footer();

    void setHeader(@NotNull Text header);

    void setFooter(@NotNull Text footer);

    void set(@NotNull Text header, @NotNull Text footer);

    void clear();

    void remove();

    boolean isRemoved();
}
