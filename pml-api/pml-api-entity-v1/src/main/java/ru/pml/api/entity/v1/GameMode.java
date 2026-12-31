package ru.pml.api.entity.v1;

import ru.pml.api.base.Stable;

/**
 * Переносимый игровой режим игрока.
 */
@Stable
public enum GameMode {
    SURVIVAL,
    CREATIVE,
    ADVENTURE,
    SPECTATOR
}
