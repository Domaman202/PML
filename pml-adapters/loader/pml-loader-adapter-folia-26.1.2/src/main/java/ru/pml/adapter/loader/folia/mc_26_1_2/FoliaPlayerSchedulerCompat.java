package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Direct Folia player scheduler calls (isolated so non-Folia servers don't load it). */
final class FoliaPlayerSchedulerCompat {
    private FoliaPlayerSchedulerCompat() {}

    static void execute(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task) {
        player.getScheduler().execute(plugin, task, null, 1L);
    }

    static void runDelayed(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task, long delayTicks) {
        player.getScheduler().runDelayed(plugin, st -> task.run(), null, delayTicks);
    }
}
