package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.network.v1.NetworkSide;
import ru.pml.core.network.v1.SimpleNetworkMessage;
import ru.pml.core.network.v1.SimpleNetworkService;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

final class FoliaNetworkService extends SimpleNetworkService implements PluginMessageListener {
    private final Plugin plugin;
    private final Set<String> registered = ConcurrentHashMap.newKeySet();

    FoliaNetworkService(Plugin plugin) {
        this.plugin = plugin;
    }

    private String wireChannel(String channelId) {
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        String c = channelId.trim();
        // Bukkit plugin channels must be namespaced (minecraft:brand style). Keep if already namespaced.
        if (c.indexOf(':') >= 0) return c.toLowerCase(Locale.ROOT);
        String safe = c.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
        return "pml:" + safe;
    }

    private void ensureRegistered(String wire) {
        if (registered.add(wire)) {
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, wire);
            Bukkit.getMessenger().registerIncomingPluginChannel(plugin, wire, this);
        }
    }

    @Override
    public void register(@NotNull String channelId, @NotNull ru.pml.api.network.v1.NetworkHandler handler) {
        String wire = wireChannel(channelId);
        ensureRegistered(wire);
        super.register(channelId, handler);
        super.register(wire, handler); // accept incoming on wire name too
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof Player)) throw new IllegalArgumentException("Expected Bukkit Player handle");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        Player p = (Player) playerHandle;
        String wire = wireChannel(channelId);
        ensureRegistered(wire);
        p.sendPluginMessage(plugin, wire, payload);
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        String wire = wireChannel(channelId);
        ensureRegistered(wire);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPluginMessage(plugin, wire, payload);
        }
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        // Dispatch under both wire and logical name when possible.
        dispatchIncoming(new SimpleNetworkMessage(channel, message, player, player.getName(), player.getUniqueId(), NetworkSide.SERVER));
        // also try without pml: prefix
        if (channel.startsWith("pml:")) {
            String logical = channel.substring(4);
            dispatchIncoming(new SimpleNetworkMessage(logical, message, player, player.getName(), player.getUniqueId(), NetworkSide.SERVER));
        }
    }

    void shutdown() {
        for (String wire : registered) {
            try { Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, wire); } catch (Throwable ignored) {}
            try { Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, wire, this); } catch (Throwable ignored) {}
        }
        registered.clear();
    }
}
