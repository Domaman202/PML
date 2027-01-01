package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Утилиты совместимости Folia/Paper/Bukkit с автоматическим fallback. */
final class FoliaCompat {

    private FoliaCompat() {}

    /**
     * Выполняет задачу на scheduler'е игрока (Folia) или на основном Bukkit scheduler'е.
     */
    static void runOnPlayer(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task) {
        try {
            FoliaPlayerSchedulerCompat.execute(plugin, player, task);
            return;
        } catch (Throwable ignored) {
            // Folia API недоступно (Paper/Bukkit без Folia) - fallback на Bukkit scheduler.
        }
        BukkitCompat.runOnPlayer(plugin, player, task);
    }

    /**
     * Выполняет задачу с задержкой на scheduler'е игрока (Folia) или на Bukkit scheduler'е.
     */
    static void runOnPlayerLater(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task, long delayTicks) {
        long delay = Math.max(1L, delayTicks);
        try {
            FoliaPlayerSchedulerCompat.runDelayed(plugin, player, task, delay);
            return;
        } catch (Throwable ignored) {
            // Folia API недоступно - fallback на Bukkit scheduler.
        }
        BukkitCompat.runOnPlayerLater(plugin, player, task, delay);
    }
}