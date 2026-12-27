package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.core.network.v1.SimpleNetworkService;

final class FoliaNetworkService extends SimpleNetworkService {
    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof Player)) throw new IllegalArgumentException("Expected Bukkit Player handle");
        Player p = (Player) playerHandle;
        // Best-effort: Bukkit plugin messaging channel (requires channel to be registered by a plugin for real transport).
        try {
            p.sendPluginMessage(Bukkit.getPluginManager().getPlugin("PML"), channelId, payload);
        } catch (Throwable t) {
            throw new UnsupportedOperationException("Failed to send plugin message on channel " + channelId + ": " + t, t);
        }
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            sendToPlayer(p, channelId, payload);
        }
    }
}
