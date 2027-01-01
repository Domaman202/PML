package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.entity.Player;

/**
 * Paper-специфичная реализация игрока.
 * Работает с Paper API, но не использует Folia-специфичные возможности
 * (региональный планировщик, async teleport и т.д.).
 * Адаптер на моменте инициализации решает, использовать BukkitPlayer, PaperPlayer или FoliaPlayer.
 */
public class PaperPlayer extends BukkitPlayer {

    PaperPlayer(Player p) {
        super(p);
    }

    static ru.pml.api.entity.v1.Player wrap(Player p) {
        return new PaperPlayer(p);
    }

    // Paper-специфичные методы можно добавить здесь по мере необходимости.
    // Наследует всю базовую логику от BukkitPlayer.
}