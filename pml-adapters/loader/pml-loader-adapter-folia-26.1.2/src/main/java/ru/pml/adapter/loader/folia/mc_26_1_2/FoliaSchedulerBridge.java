package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;

/**
 * Minimal scheduler bridge for Folia/Paper.
 *
 * <p>Folia has no global main-thread scheduler; this bridge exposes safe
 * global/async/region scheduling primitives for adapters/mod code.</p>
 */
public final class FoliaSchedulerBridge {

    private final Plugin plugin;

    public FoliaSchedulerBridge(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    /** Runs a task on Folia global region scheduler. */
    public void runGlobal(@NotNull Runnable task) {
        Bukkit.getGlobalRegionScheduler().execute(plugin, task);
    }

    /** Runs an async task. */
    public void runAsync(@NotNull Runnable task) {
        Bukkit.getAsyncScheduler().runNow(plugin, scheduledTask -> task.run());
    }

    /** Runs an async task after delay. */
    public void runAsyncLater(@NotNull Runnable task, long delay, @NotNull TimeUnit unit) {
        Bukkit.getAsyncScheduler().runDelayed(plugin, scheduledTask -> task.run(), delay, unit);
    }

    /** Runs task on the region owning the location. */
    public void runAt(@NotNull Location location, @NotNull Runnable task) {
        Bukkit.getRegionScheduler().execute(plugin, location, task);
    }

    /** Runs task on the region owning the entity. */
    public void runFor(@NotNull Entity entity, @NotNull Runnable task) {
        entity.getScheduler().execute(plugin, task, null, 1L);
    }

    /** @return owning plugin */
    public @NotNull Plugin plugin() {
        return plugin;
    }
}
