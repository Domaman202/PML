package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.Position;

import java.util.Optional;

/**
 * Folia-специфичная реализация игрока.
 * Использует региональный планировщик Folia и асинхронный телепорт.
 * Адаптер на моменте инициализации решает, использовать этот класс или BukkitPlayer/PaperPlayer.
 */
final class FoliaPlayer extends PaperPlayer {

    FoliaPlayer(Player p) {
        super(p);
    }

    static ru.pml.api.entity.v1.Player wrap(Player p) {
        return new FoliaPlayer(p);
    }

    @Override
    protected void runOnEntity(Runnable r) {
        // Folia: используем региональный планировщик для выполнения в потоке региона игрока.
        EntityScheduler scheduler = (EntityScheduler) p.getScheduler();
        scheduler.execute(FoliaPmlLoaderAdapter.plugin(), r, null, 0L);
    }

    @Override
    public boolean teleport(@NotNull Position position) {
        if (position == null) return false;
        World w = Bukkit.getWorld(position.world().toString());
        if (w == null) w = Bukkit.getWorld(position.world().path());
        if (w == null) return false;
        Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
        // Folia: prefer async teleport; sync cross-region teleport is unsafe.
        p.teleportAsync(loc);
        return true;
    }
}