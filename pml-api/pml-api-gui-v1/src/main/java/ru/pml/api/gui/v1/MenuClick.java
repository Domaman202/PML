package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;

/**
 * Click context for a menu item.
 */
@Stable
public interface MenuClick {
    @NotNull PlayerAudience player();
    int slot();
    @NotNull ClickType type();

    /** Closes the menu for the player. */
    void close();

    enum ClickType {
        LEFT,
        RIGHT,
        SHIFT_LEFT,
        SHIFT_RIGHT,
        MIDDLE,
        DROP,
        NUMBER_KEY,
        OTHER
    }
}
