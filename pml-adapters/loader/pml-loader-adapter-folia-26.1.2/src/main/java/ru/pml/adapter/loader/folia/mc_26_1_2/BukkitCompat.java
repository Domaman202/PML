package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Базовые утилиты совместимости для Bukkit/Paper (без Folia-only API). */
final class BukkitCompat {

    private BukkitCompat() {}

    /**
     * Выполняет задачу на Bukkit scheduler'е игрока.
     */
    static void runOnPlayer(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }

    /**
     * Выполняет задачу с задержкой на Bukkit scheduler'е игрока.
     */
    static void runOnPlayerLater(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task, long delayTicks) {
        long delay = Math.max(1L, delayTicks);
        Bukkit.getScheduler().runTaskLater(plugin, task, delay);
    }
}