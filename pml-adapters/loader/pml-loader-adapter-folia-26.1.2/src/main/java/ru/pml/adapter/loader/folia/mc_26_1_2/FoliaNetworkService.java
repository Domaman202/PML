package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.network.v1.NetworkSide;
import ru.pml.core.network.v1.PmlNetWire;
import ru.pml.core.network.v1.SimpleNetworkMessage;
import ru.pml.core.network.v1.SimpleNetworkService;

/**
 * Folia/Bukkit transport for PML networking.
 *
 * <p>Wire-compatible with Fabric adapter: single channel {@code pml:net} and payload
 * format [int channelUtf8Len][channelUtf8Bytes][int payloadLen][payloadBytes] (see {@link PmlNetWire}).</p>
 */
final class FoliaNetworkService extends SimpleNetworkService implements PluginMessageListener {

    private final Plugin plugin;
    private volatile boolean initialized;

    FoliaNetworkService(Plugin plugin) {
        this.plugin = plugin;
        ensureInitialized();
    }

    /** Test/smoke constructor: no Bukkit channel registration. */
    FoliaNetworkService() {
        this.plugin = null;
    }

    private synchronized void ensureInitialized() {
        if (initialized || plugin == null) return;
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL, this);
        initialized = true;
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof Player)) throw new IllegalArgumentException("Expected Bukkit Player handle");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ensureInitialized();
        ((Player) playerHandle).sendPluginMessage(plugin, PmlNetWire.WIRE_CHANNEL, PmlNetWire.encode(channelId, payload));
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ensureInitialized();
        byte[] wire = PmlNetWire.encode(channelId, payload);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPluginMessage(plugin, PmlNetWire.WIRE_CHANNEL, wire);
        }
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!PmlNetWire.WIRE_CHANNEL.equals(channel)) return;
        PmlNetWire.Decoded decoded = PmlNetWire.decode(message);
        String senderName = null;
        java.util.UUID senderId = null;
        try { senderName = player == null ? null : player.getName(); } catch (Throwable ignored) {}
        try { senderId = player == null ? null : player.getUniqueId(); } catch (Throwable ignored) {}
        dispatchIncoming(new SimpleNetworkMessage(decoded.channel(), decoded.payload(), player, senderName, senderId, NetworkSide.SERVER));
    }

    void shutdown() {
        if (plugin == null) return;
        try { Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL); } catch (Throwable ignored) {}
        try { Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL, this); } catch (Throwable ignored) {}
        initialized = false;
    }
}
