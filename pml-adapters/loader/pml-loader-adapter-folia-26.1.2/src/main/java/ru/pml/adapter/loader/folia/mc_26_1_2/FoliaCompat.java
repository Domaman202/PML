package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Small Folia/Paper/Bukkit compatibility helpers. */
final class FoliaCompat {
    private static final boolean FOLIA_PLAYER_SCHEDULER = detectPlayerScheduler();

    private FoliaCompat() {}

    private static boolean detectPlayerScheduler() {
        try {
            Class.forName("io.papermc.paper.threadedregions.scheduler.EntityScheduler");
            Player.class.getMethod("getScheduler");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean hasPlayerScheduler() {
        return FOLIA_PLAYER_SCHEDULER;
    }

    static void runOnPlayer(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task) {
        if (FOLIA_PLAYER_SCHEDULER) {
            try {
                FoliaPlayerSchedulerCompat.execute(plugin, player, task);
                return;
            } catch (Throwable ignored) {
                // fall through
            }
        }
        try {
            // Paper/Bukkit fallback
            Bukkit.getScheduler().runTask(plugin, task);
        } catch (Throwable t) {
            task.run();
        }
    }

    static void runOnPlayerLater(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task, long delayTicks) {
        long delay = Math.max(1L, delayTicks);
        if (FOLIA_PLAYER_SCHEDULER) {
            try {
                FoliaPlayerSchedulerCompat.runDelayed(plugin, player, task, delay);
                return;
            } catch (Throwable ignored) {
                // fall through
            }
        }
        try {
            Bukkit.getScheduler().runTaskLater(plugin, task, delay);
        } catch (Throwable t) {
            task.run();
        }
    }
}
