package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.network.v1.NetworkSide;
import ru.pml.core.network.v1.PmlNetWire;
import ru.pml.core.network.v1.SimpleNetworkMessage;
import ru.pml.core.network.v1.SimpleNetworkService;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/**
 * Folia transport for PML networking.
 *
 * <p>Uses vanilla Minecraft {@code CustomPacketPayload} packets via NMS reflection,
 * so it is wire-compatible with the Fabric adapter (both speak the same protocol).
 * Falls back to Bukkit plugin messaging if NMS is unavailable.</p>
 *
 * <p>Payload format: single channel {@code pml:net} with wire format
 * [int channelUtf8Len][channelUtf8Bytes][int payloadLen][payloadBytes] (see {@link PmlNetWire}).</p>
 */
final class FoliaNetworkService extends SimpleNetworkService implements PluginMessageListener {

    private final Plugin plugin;
    private volatile boolean initialized;

    // NMS reflective handles
    private volatile Object minecraftServer;
    private volatile Method getPlayerList;
    private volatile Method getPlayers;
    private volatile Method sendPacket;
    private volatile Class<?> clientboundCustomPayloadPacketClass;
    private volatile Class<?> customPacketPayloadTypeClass;
    private volatile Class<?> identifierClass;
    private volatile Method identifierParse;
    private volatile Object pmlNetType;
    private volatile Field craftPlayerHandleField;
    private volatile Field entityPlayerConnectionField;
    private volatile boolean nmsAvailable;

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
        try {
            initNms();
            nmsAvailable = true;
            ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] NMS networking available");
        } catch (Throwable t) {
            ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] NMS init failed, falling back to Bukkit plugin messaging: " + t.getMessage());
            initBukkitFallback();
            nmsAvailable = false;
        }
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR)
            public void onJoin(PlayerJoinEvent event) {
                ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] Player joined: " + event.getPlayer().getName());
                try { sendHandshake(event.getPlayer()); } catch (Throwable ignored) {}
            }

            @EventHandler(priority = EventPriority.MONITOR)
            public void onQuit(PlayerQuitEvent event) {
                try { clearPeerCapabilities(event.getPlayer(), event.getPlayer().getUniqueId()); } catch (Throwable ignored) {}
            }
        }, plugin);
        initialized = true;
        ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] Network initialized (nms=" + nmsAvailable + ", wire=" + PmlNetWire.WIRE_CHANNEL + ")");
    }

    private void initNms() throws Exception {
        // Try common NMS package patterns for MC 26.1.2
        String[] candidates = {
            "v26_1_2", "v26_1_2_R1", "v26_1_2_R2",
            "v26_1_R1", "v26_1_R2", "v26_1_R3",
            "v26_R1", "v26_R2",
            "v1_21_R1", "v1_21_R2", "v1_21_R3", "v1_21_R4", "v1_21_R5",
            "v26_2_R1", "v27_R1",
        };
        String nmsVer = null;
        for (String c : candidates) {
            try {
                Class.forName("net.minecraft.server." + c + ".MinecraftServer");
                nmsVer = c;
                break;
            } catch (ClassNotFoundException ignored) {}
        }
        if (nmsVer == null) {
            throw new RuntimeException("No NMS package found for MC 26.1.2");
        }
        ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] Detected NMS version: " + nmsVer);

        String serverPkg = "net.minecraft.server." + nmsVer;

        // MinecraftServer.getServer()
        Class<?> msClass = Class.forName(serverPkg + ".MinecraftServer");
        Method getServer = msClass.getMethod("getServer");
        minecraftServer = getServer.invoke(null);

        // PlayerList
        Class<?> playerListClass = Class.forName(serverPkg + ".PlayerList");
        getPlayerList = msClass.getMethod("getPlayerList");
        Object playerList = getPlayerList.invoke(minecraftServer);
        getPlayers = playerListClass.getMethod("getPlayers");

        // EntityPlayer.connection -> ServerGamePacketListenerImpl.sendPacket
        Class<?> entityPlayerClass = Class.forName(serverPkg + ".EntityPlayer");
        craftPlayerHandleField = Class.forName("org.bukkit.craftbukkit." + nmsVer + ".entity.CraftPlayer").getField("handle");
        entityPlayerConnectionField = entityPlayerClass.getField("connection");
        Class<?> connectionClass = Class.forName(serverPkg + ".network.ServerGamePacketListenerImpl");
        sendPacket = connectionClass.getMethod("sendPacket", Class.forName(serverPkg + ".network.Packet"));

        // CustomPacketPayload.Type
        customPacketPayloadTypeClass = Class.forName(serverPkg + ".network.protocol.common.custom.CustomPacketPayload$Type");

        // Identifier
        identifierClass = Class.forName(serverPkg + ".resources.Identifier");
        identifierParse = identifierClass.getMethod("parse", String.class);
        Object wireId = identifierParse.invoke(null, PmlNetWire.WIRE_CHANNEL);

        // CustomPacketPayload.Type(Identifier)
        java.lang.reflect.Constructor<?> typeCtor = customPacketPayloadTypeClass.getConstructor(identifierClass);
        pmlNetType = typeCtor.newInstance(wireId);

        // ClientboundCustomPayloadPacket(Type, byte[])
        Class<?> clientboundClass = Class.forName(serverPkg + ".network.protocol.common.ClientboundCustomPayloadPacket");
        clientboundCustomPayloadPacketClass = clientboundClass;

        ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] NMS custom payload loaded (nms=" + nmsVer + ")");
    }

    private void initBukkitFallback() {
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL, this);
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof Player)) throw new IllegalArgumentException("Expected Bukkit Player handle");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ensureInitialized();
        if (nmsAvailable) {
            sendNmsPacket(playerHandle, channelId, payload);
        } else {
            ((Player) playerHandle).sendPluginMessage(plugin, PmlNetWire.WIRE_CHANNEL, PmlNetWire.encode(channelId, payload));
        }
    }

    private void sendNmsPacket(Object playerHandle, String channelId, byte[] payload) {
        try {
            Object craftPlayer = craftPlayerHandleField.get(playerHandle);
            Object connection = entityPlayerConnectionField.get(craftPlayer);
            Object identifier = identifierParse.invoke(null, channelId);
            Object packet = clientboundCustomPayloadPacketClass.getConstructor(customPacketPayloadTypeClass, byte[].class)
                    .newInstance(pmlNetType, payload);
            sendPacket.invoke(connection, packet);
        } catch (Throwable t) {
            ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] sendNmsPacket failed: " + t);
            t.printStackTrace();
        }
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ensureInitialized();
        if (nmsAvailable) {
            try {
                Object playerList = getPlayerList.invoke(minecraftServer);
                java.util.List<Object> players = (java.util.List<Object>) getPlayers.invoke(playerList);
                byte[] wire = PmlNetWire.encode(channelId, payload);
                for (Object p : players) {
                    sendNmsPacket(p, channelId, wire);
                }
            } catch (Throwable t) {
                ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] broadcast failed: " + t);
            }
        } else {
            byte[] wire = PmlNetWire.encode(channelId, payload);
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendPluginMessage(plugin, PmlNetWire.WIRE_CHANNEL, wire);
            }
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
        boolean knownBefore = player != null && peerCapabilities(player.getUniqueId()).isPresent();
        dispatchIncoming(new SimpleNetworkMessage(decoded.channel(), decoded.payload(), player, senderName, senderId, NetworkSide.SERVER));
        if (PmlNetWire.HANDSHAKE_CHANNEL.equals(decoded.channel()) && player != null && !knownBefore) {
            ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] Received handshake from " + player.getName());
            try { sendHandshake(player); } catch (Throwable ignored) {}
        }
    }

    private void sendHandshake(@NotNull Player player) {
        if (player == null || plugin == null) return;
        ru.pml.loader.api.Logger.stdout().info("[PML][NET][FOLIA] Sending handshake to " + player.getName());
        sendToPlayer(player, PmlNetWire.HANDSHAKE_CHANNEL, handshakePayload());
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
        if (!nmsAvailable) {
            try { Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL); } catch (Throwable ignored) {}
            try { Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL, this); } catch (Throwable ignored) {}
        }
        initialized = false;
    }
}
