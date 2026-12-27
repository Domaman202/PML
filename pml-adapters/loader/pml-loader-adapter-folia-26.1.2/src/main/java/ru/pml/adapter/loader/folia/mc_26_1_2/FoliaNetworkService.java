package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.network.v1.NetworkSide;
import ru.pml.core.network.v1.SimpleNetworkMessage;
import ru.pml.core.network.v1.SimpleNetworkService;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Folia/Bukkit transport for PML networking.
 *
 * <p>Wire-compatible with Fabric adapter: single channel {@code pml:net} and payload
 * format [UTF channelId][int length][bytes payload].</p>
 */
final class FoliaNetworkService extends SimpleNetworkService implements PluginMessageListener {
    static final String WIRE_CHANNEL = "pml:net";

    private final Plugin plugin;
    private volatile boolean initialized;

    FoliaNetworkService(Plugin plugin) {
        this.plugin = plugin;
        ensureInitialized();
    }

    private synchronized void ensureInitialized() {
        if (initialized) return;
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, WIRE_CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, WIRE_CHANNEL, this);
        initialized = true;
    }

    static byte[] encode(String channelId, byte[] payload) {
        try {
            byte[] ch = channelId.getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(baos);
            out.writeInt(ch.length);
            out.write(ch);
            out.writeInt(payload.length);
            out.write(payload);
            out.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to encode PML network payload", e);
        }
    }

    static Decoded decode(byte[] message) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
            int chLen = in.readInt();
            if (chLen < 0 || chLen > 32767) throw new IOException("Bad channel length: " + chLen);
            byte[] ch = new byte[chLen];
            in.readFully(ch);
            int len = in.readInt();
            if (len < 0) throw new IOException("Negative payload length: " + len);
            byte[] payload = new byte[len];
            in.readFully(payload);
            return new Decoded(new String(ch, StandardCharsets.UTF_8), payload);
        } catch (IOException e) {
            throw new RuntimeException("Failed to decode PML network payload", e);
        }
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof Player)) throw new IllegalArgumentException("Expected Bukkit Player handle");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ensureInitialized();
        ((Player) playerHandle).sendPluginMessage(plugin, WIRE_CHANNEL, encode(channelId, payload));
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ensureInitialized();
        byte[] wire = encode(channelId, payload);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPluginMessage(plugin, WIRE_CHANNEL, wire);
        }
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!WIRE_CHANNEL.equals(channel)) return;
        Decoded decoded = decode(message);
        dispatchIncoming(new SimpleNetworkMessage(decoded.channel, decoded.payload, player, player.getName(), player.getUniqueId(), NetworkSide.SERVER));
    }

    void shutdown() {
        try { Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, WIRE_CHANNEL); } catch (Throwable ignored) {}
        try { Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, WIRE_CHANNEL, this); } catch (Throwable ignored) {}
        initialized = false;
    }

    static final class Decoded {
        final String channel;
        final byte[] payload;
        Decoded(String channel, byte[] payload) {
            this.channel = channel;
            this.payload = payload;
        }
    }
}
