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
        try {
            FoliaPlayerSchedulerCompat.execute(plugin, player, task);
            return;
        } catch (LinkageError | IllegalStateException | UnsupportedOperationException ignored) {
            // Paper/Bukkit fallback ниже (метод Folia отсутствует или плагин отключён)
        }
        try {
            Bukkit.getScheduler().runTask(plugin, task);
        } catch (IllegalStateException | UnsupportedOperationException t) {
            task.run();
        }
    }

    /**
     * Выполняет задачу с задержкой на scheduler'е игрока (Folia) или на Bukkit scheduler'е.
     */
    static void runOnPlayerLater(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task, long delayTicks) {
        long delay = Math.max(1L, delayTicks);
        try {
            FoliaPlayerSchedulerCompat.runDelayed(plugin, player, task, delay);
            return;
        } catch (LinkageError | IllegalStateException | UnsupportedOperationException ignored) {
            // Paper/Bukkit fallback ниже
        }
        try {
            Bukkit.getScheduler().runTaskLater(plugin, task, delay);
        } catch (IllegalStateException | UnsupportedOperationException t) {
            task.run();
        }
    }
}
