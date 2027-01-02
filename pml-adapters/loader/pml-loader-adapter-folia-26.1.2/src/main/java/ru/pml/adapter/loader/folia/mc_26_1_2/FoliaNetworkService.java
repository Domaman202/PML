package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.network.v1.NetworkSide;
import ru.pml.core.network.v1.PmlNetWire;
import ru.pml.core.network.v1.SimpleNetworkMessage;
import ru.pml.core.network.v1.SimpleNetworkService;

import java.util.Optional;
import java.io.IOException;
import java.util.UUID;

/** Folia-специфичная реализация сети. Использует региональный планировщик Folia для выполнения задач. */
class FoliaNetworkService extends BukkitNetworkService {
    FoliaNetworkService(Plugin plugin) {
        super(plugin);
    }

    FoliaNetworkService() {
        super();
    }

    /** Folia: используем региональный планировщик игрока вместо Bukkit scheduler. */
    @Override
    protected void scheduleHandshake(@NotNull Player player) {
        FoliaCompat.runOnPlayerLater(plugin, player, () -> sendHandshake(player), 20L);
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!PmlNetWire.WIRE_CHANNEL.toString().equals(channel)) return;
        final PmlNetWire.Decoded decoded = PmlNetWire.decode(message);
        String senderName = player == null ? null : player.getName();
        UUID senderId = player == null ? null : player.getUniqueId();
        final String finalSenderName = senderName;
        final UUID finalSenderId = senderId;
        final Runnable work = () -> {
            boolean knownBefore = player != null && peerCapabilities(player.getUniqueId()).isPresent();
            try {
                dispatchIncoming(new SimpleNetworkMessage(decoded.channel(), decoded.payload(), player, finalSenderName, finalSenderId, NetworkSide.SERVER));
            } catch (IOException e) {
                e.printStackTrace();
            }
            if (PmlNetWire.HANDSHAKE_CHANNEL.equals(decoded.channel()) && player != null && !knownBefore) {
                LOG.info("Received handshake from " + player.getName());
                sendHandshake(player);
            }
        };
        if (player != null) {
            player.getScheduler().run(plugin, scheduledTask -> work.run(), null);
            return;
        }
        Bukkit.getGlobalRegionScheduler().execute(plugin, work);
    }
}