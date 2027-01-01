package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Небольшие утилиты совместимости Folia/Paper/Bukkit. */
final class FoliaCompat {

    private FoliaCompat() {}

    /**
     * Выполняет задачу на scheduler'е игрока (Folia) или на основном Bukkit scheduler'е.
     */
    static void runOnPlayer(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task) {
        FoliaPlayerSchedulerCompat.execute(plugin, player, task);
    }

    /**
     * Выполняет задачу с задержкой на scheduler'е игрока (Folia) или на Bukkit scheduler'е.
     */
    static void runOnPlayerLater(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task, long delayTicks) {
        long delay = Math.max(1L, delayTicks);
        FoliaPlayerSchedulerCompat.runDelayed(plugin, player, task, delay);
    }
}