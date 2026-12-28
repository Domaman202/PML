package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;

/** Small Folia/Paper/Bukkit compatibility helpers. */
final class FoliaCompat {
    private static final boolean FOLIA_PLAYER_SCHEDULER;
    private static final boolean FOLIA_REGION_SCHEDULER;

    static {
        boolean ps = false;
        boolean rs = false;
        try {
            Player.class.getMethod("getScheduler");
            ps = true;
        } catch (Throwable ignored) {}
        try {
            Bukkit.class.getMethod("getGlobalRegionScheduler");
            rs = true;
        } catch (Throwable ignored) {}
        FOLIA_PLAYER_SCHEDULER = ps;
        FOLIA_REGION_SCHEDULER = rs;
    }

    private FoliaCompat() {}

    static boolean hasPlayerScheduler() {
        return FOLIA_PLAYER_SCHEDULER;
    }

    static boolean hasRegionScheduler() {
        return FOLIA_REGION_SCHEDULER;
    }

    static void runOnPlayer(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task) {
        if (FOLIA_PLAYER_SCHEDULER) {
            try {
                Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
                Method exec = scheduler.getClass().getMethod("execute", Plugin.class, Runnable.class, Runnable.class, long.class);
                exec.invoke(scheduler, plugin, task, null, 1L);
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
                Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
                // EntityScheduler#runDelayed(Plugin, Consumer<ScheduledTask>, Runnable, long)
                for (Method m : scheduler.getClass().getMethods()) {
                    if (!"runDelayed".equals(m.getName()) || m.getParameterCount() != 4) continue;
                    m.invoke(scheduler, plugin, (java.util.function.Consumer<Object>) st -> task.run(), null, delay);
                    return;
                }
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
