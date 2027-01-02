package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import java.io.IOException;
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

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Базовая реализация сети для Bukkit/Paper (без Folia-only API). */
class BukkitNetworkService extends SimpleNetworkService implements PluginMessageListener {

    protected static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("NET/BUKKIT");
    protected final Plugin plugin;
    protected volatile boolean initialized;
    /** Игроки, которым уже отправлен handshake в текущей сессии (избегаем дублей). */
    protected final Set<UUID> handshakeSent = Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());

    BukkitNetworkService(Plugin plugin) {
        this.plugin = plugin;
        ensureInitialized();
    }

    /** Конструктор для тестов/ smoke: без регистрации Bukkit-каналов. */
    BukkitNetworkService() {
        this.plugin = null;
    }

    protected synchronized void ensureInitialized() {
        if (initialized || plugin == null) return;

        String wire = PmlNetWire.WIRE_CHANNEL.toString();
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, wire);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, wire, this);

        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR)
            public void onJoin(PlayerJoinEvent event) {
                final Player p = event.getPlayer();
                LOG.info("Player joined: " + p.getName());
                scheduleHandshake(p);
            }

            @EventHandler(priority = EventPriority.MONITOR)
            public void onChannelRegister(PlayerRegisterChannelEvent event) {
                if (!PmlNetWire.WIRE_CHANNEL.toString().equals(event.getChannel())) return;
                Player p = event.getPlayer();
                LOG.info("Player registered channel " + event.getChannel() + ": " + p.getName());
                sendHandshake(p);
            }

            @EventHandler(priority = EventPriority.MONITOR)
            public void onQuit(PlayerQuitEvent event) {
                handshakeSent.remove(event.getPlayer().getUniqueId());
                clearPeerCapabilities(event.getPlayer(), event.getPlayer().getUniqueId());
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
            Bukkit.getScheduler().runTask(plugin, work);
            return;
        }
        Bukkit.getScheduler().runTask(plugin, work);
    }

    /** Планирует отправку handshake после входа игрока (Bukkit scheduler). */
    protected void scheduleHandshake(@NotNull Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> sendHandshake(player), 20L);
    }

    protected void sendHandshake(@NotNull Player player) {
        if (player == null || plugin == null) return;
        if (!handshakeSent.add(player.getUniqueId())) return;
        LOG.info("Sending handshake to " + player.getName());
        sendToPlayer(player, PmlNetWire.HANDSHAKE_CHANNEL, handshakePayload());
        LOG.info("Handshake sent to " + player.getName());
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
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL.toString());
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, PmlNetWire.WIRE_CHANNEL.toString(), this);
        handshakeSent.clear();
        initialized = false;
    }
}