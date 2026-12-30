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
import java.util.UUID;

/**
 * Транспорт PML networking для Folia/Paper.
 *
 * <p>Использует Bukkit plugin messaging на канале {@code pml:net} с wire-форматом
 * {@link PmlNetWire}, совместимым с Fabric-адаптером.</p>
 */
final class FoliaNetworkService extends SimpleNetworkService implements PluginMessageListener {

    private static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("NET/FOLIA");
    private final Plugin plugin;
    private volatile boolean initialized;

    FoliaNetworkService(Plugin plugin) {
        this.plugin = plugin;
        ensureInitialized();
    }

    /** Конструктор для тестов/ smoke: без регистрации Bukkit-каналов. */
    FoliaNetworkService() {
        this.plugin = null;
    }

    private synchronized void ensureInitialized() {
        if (initialized || plugin == null) return;

        String wire = PmlNetWire.WIRE_CHANNEL.toString();
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, wire);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, wire, this);

        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR)
            public void onJoin(PlayerJoinEvent event) {
                final Player p = event.getPlayer();
                LOG.info("Player joined: " + p.getName());
                // Delay: plugin messages/custom payloads can be dropped if sent too early in join.
                try {
                    FoliaCompat.runOnPlayerLater(plugin, p, () -> {
                        try { sendHandshake(p); } catch (Throwable t) { LOG.warn("Failed to send handshake on join to " + p.getName() + ": " + t); }
                    }, 20L);
                } catch (Throwable t) {
                    // Fallback (non-Folia / unexpected): try immediate send.
                    try { sendHandshake(p); } catch (Throwable t2) { LOG.warn("Failed to send handshake on join to " + p.getName() + ": " + t2); }
                }
            }

            @EventHandler(priority = EventPriority.MONITOR)
            public void onChannelRegister(PlayerRegisterChannelEvent event) {
                try {
                    if (!PmlNetWire.WIRE_CHANNEL.toString().equals(event.getChannel())) return;
                    Player p = event.getPlayer();
                    LOG.info("Player registered channel " + event.getChannel() + ": " + p.getName());
                    sendHandshake(p);
                } catch (Throwable t) {
                    LOG.warn("Failed to send handshake on channel register: " + t);
                }
            }

            @EventHandler(priority = EventPriority.MONITOR)
            public void onQuit(PlayerQuitEvent event) {
                try { clearPeerCapabilities(event.getPlayer(), event.getPlayer().getUniqueId()); } catch (Throwable ignored) {}
            }
        }, plugin);

        initialized = true;
        LOG.info("Network initialized (transport=bukkit-plugin-messaging, wire=" + PmlNetWire.WIRE_CHANNEL + ")");
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull Identifier channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof Player)) throw new IllegalArgumentException("Expected Bukkit Player handle");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null) throw new IllegalArgumentException("channelId must not be null");
        ensureInitialized();
        ((Player) playerHandle).sendPluginMessage(plugin, PmlNetWire.WIRE_CHANNEL.toString(), PmlNetWire.encode(channelId, payload));
    }

    @Override
    public void broadcast(@NotNull Identifier channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null) throw new IllegalArgumentException("channelId must not be null");
        ensureInitialized();
        byte[] wire = PmlNetWire.encode(channelId, payload);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPluginMessage(plugin, PmlNetWire.WIRE_CHANNEL.toString(), wire);
        }
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!PmlNetWire.WIRE_CHANNEL.toString().equals(channel)) return;
        final PmlNetWire.Decoded decoded = PmlNetWire.decode(message);
        String senderName = null;
        UUID senderId = null;
        try { senderName = player == null ? null : player.getName(); } catch (Throwable ignored) {}
        try { senderId = player == null ? null : player.getUniqueId(); } catch (Throwable ignored) {}
        final String finalSenderName = senderName;
        final UUID finalSenderId = senderId;
        final Runnable work = () -> {
            boolean knownBefore = player != null && peerCapabilities(player.getUniqueId()).isPresent();
            dispatchIncoming(new SimpleNetworkMessage(decoded.channel(), decoded.payload(), player, finalSenderName, finalSenderId, NetworkSide.SERVER));
            if (PmlNetWire.HANDSHAKE_CHANNEL.equals(decoded.channel()) && player != null && !knownBefore) {
                LOG.info("Received handshake from " + player.getName());
                try { sendHandshake(player); } catch (Throwable t) { LOG.warn("Failed to reply handshake to " + player.getName() + ": " + t); }
            }
        };
        if (player != null) {
            try {
                player.getScheduler().run(plugin, scheduledTask -> work.run(), null);
                return;
            } catch (Throwable ignored) {}
        }
        try {
            Bukkit.getGlobalRegionScheduler().execute(plugin, work);
        } catch (Throwable t) {
            work.run();
        }
    }

    private void sendHandshake(@NotNull Player player) {
        if (player == null || plugin == null) return;
        LOG.info("Sending handshake to " + player.getName());
        try {
            sendToPlayer(player, PmlNetWire.HANDSHAKE_CHANNEL, handshakePayload());
            LOG.info("Handshake sent to " + player.getName());
        } catch (Throwable t) {
            LOG.warn("Handshake send failed to " + player.getName() + ": " + t);
        }
    }

    @Override
    public @NotNull Optional<ru.pml.api.network.v1.NetworkCapabilities> peerCapabilities(@NotNull Object playerHandle) {
        if (playerHandle instanceof Player) {
            UUID id = ((Player) playerHandle).getUniqueId();
            Optional<ru.pml.api.network.v1.NetworkCapabilities> byUuid = super.peerCapabilities(id);
            if (byUuid.isPresent()) return byUuid;
        }
        return super.peerCapabilities(playerHandle);
    }

    void shutdown() {
        if (plugin == null) return;
        try { Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL.toString()); } catch (Throwable ignored) {}
        try { Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL.toString(), this); } catch (Throwable ignored) {}
        initialized = false;
    }
}
