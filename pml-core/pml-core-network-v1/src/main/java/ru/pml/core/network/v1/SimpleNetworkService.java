package ru.pml.core.network.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.api.network.v1.NetworkCapabilities;
import ru.pml.api.network.v1.NetworkHandler;
import ru.pml.api.network.v1.NetworkMessage;
import ru.pml.api.network.v1.NetworkService;
import ru.pml.api.network.v1.NetworkSide;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import ru.pml.loader.api.Logger;

/**
 * Base network service with local handler registry and dispatch helper.
 * Platform adapters may extend this and override send methods.
 */
public class SimpleNetworkService implements NetworkService {

    private final Map<Identifier, NetworkHandler> handlers = new ConcurrentHashMap<Identifier, NetworkHandler>();
    private volatile NetworkCapabilities localCapabilities = NetworkCapabilities.of("pml:core");
    private final Map<UUID, NetworkCapabilities> peerCapabilitiesByUuid = new ConcurrentHashMap<UUID, NetworkCapabilities>();
    private final Map<Integer, NetworkCapabilities> peerCapabilitiesByHandle = new ConcurrentHashMap<Integer, NetworkCapabilities>();
    private volatile NetworkCapabilities serverCapabilities;

    @Override
    public void register(@NotNull Identifier channelId, @NotNull NetworkHandler handler) {
        if (channelId == null) throw new IllegalArgumentException("channelId must not be null");
        if (handler == null) throw new IllegalArgumentException("handler must not be null");
        handlers.put(channelId, handler);
        advertiseChannel(channelId);
    }

    @Override
    public boolean unregister(@NotNull Identifier channelId) {
        if (channelId == null) return false;
        return handlers.remove(channelId) != null;
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull Identifier channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("sendToPlayer is not supported by SimpleNetworkService");
    }

    @Override
    public void broadcast(@NotNull Identifier channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("broadcast is not supported by SimpleNetworkService");
    }

    @Override
    public void sendToServer(@NotNull Identifier channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("sendToServer is not supported by SimpleNetworkService");
    }

    /**
     * Dispatches an incoming message to a registered handler.
     *
     * <p>Internal handshake messages ({@link PmlNetWire#HANDSHAKE_CHANNEL}) are consumed
     * to update peer capabilities and are not forwarded to user handlers.</p>
     *
     * @return {@code true} if a handler was found and invoked (or handshake consumed)
     */
    public boolean dispatchIncoming(@NotNull NetworkMessage message) {
        if (message == null) throw new IllegalArgumentException("message must not be null");
        if (PmlNetWire.HANDSHAKE_CHANNEL.equals(message.channelId())) {
            handleHandshake(message);
            return true;
        }
        NetworkHandler handler = handlers.get(message.channelId());
        if (handler == null) return false;
        try {
            handler.onMessage(message);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to handle network message on channel '" + message.channelId() + "'", e);
        }
        return true;
    }

    /**
     * Convenience dispatch helper for tests/local use.
     */
    public boolean dispatchIncoming(@NotNull Identifier channelId,
                                    byte @NotNull [] payload,
                                    @NotNull NetworkSide side) {
        return dispatchIncoming(SimpleNetworkMessage.incoming(channelId, payload, side));
    }

    /** @return registered handler for channel, or {@code null} */
    public NetworkHandler handler(@NotNull Identifier channelId) {
        if (channelId == null) return null;
        return handlers.get(channelId);
    }

    @Override
    public @NotNull NetworkCapabilities localCapabilities() {
        return localCapabilities;
    }

    /**
     * Sets local capabilities advertised in handshake.
     */
    public void setLocalCapabilities(@NotNull NetworkCapabilities localCapabilities) {
        if (localCapabilities == null) throw new IllegalArgumentException("localCapabilities must not be null");
        this.localCapabilities = localCapabilities;
    }

    /** Adds a channel id to advertised local capabilities (best-effort, for handshake/canSend checks). */
    public void advertiseChannel(@NotNull Identifier channelId) {
        if (channelId == null) return;
        advertiseCapability(channelId.toString());
    }

    /** Adds a custom capability string to advertised local capabilities. */
    public synchronized void advertiseCapability(@NotNull String capability) {
        if (capability == null) return;
        String cap = capability.trim();
        if (cap.isEmpty()) return;
        NetworkCapabilities cur = this.localCapabilities;
        if (cur != null && cur.has(cap)) return;
        java.util.LinkedHashSet<String> caps = new java.util.LinkedHashSet<String>();
        if (cur != null) caps.addAll(cur.capabilities());
        caps.add(cap);
        this.localCapabilities = NetworkCapabilities.of(cur == null ? NetworkCapabilities.PROTOCOL_VERSION : cur.protocolVersion(), caps);
    }

    @Override
    public @NotNull Optional<NetworkCapabilities> serverCapabilities() {
        return Optional.ofNullable(serverCapabilities);
    }

    @Override
    public @NotNull Optional<NetworkCapabilities> peerCapabilities(@NotNull Object playerHandle) {
        if (playerHandle == null) return Optional.empty();
        NetworkCapabilities byHandle = peerCapabilitiesByHandle.get(System.identityHashCode(playerHandle));
        if (byHandle != null) return Optional.of(byHandle);
        return Optional.empty();
    }

    /**
     * Returns peer capabilities by player UUID (server-side).
     */
    public @NotNull Optional<NetworkCapabilities> peerCapabilities(@NotNull UUID playerId) {
        if (playerId == null) return Optional.empty();
        NetworkCapabilities caps = peerCapabilitiesByUuid.get(playerId);
        return caps == null ? Optional.<NetworkCapabilities>empty() : Optional.of(caps);
    }

    /**
     * Clears stored capabilities for a disconnected peer.
     */
    public void clearPeerCapabilities(@Nullable Object playerHandle, @Nullable UUID playerId) {
        if (playerHandle != null) peerCapabilitiesByHandle.remove(System.identityHashCode(playerHandle));
        if (playerId != null) peerCapabilitiesByUuid.remove(playerId);
    }

    /**
     * Clears stored server capabilities (client-side disconnect).
     */
    public void clearServerCapabilities() {
        this.serverCapabilities = null;
    }

    /** @return encoded local handshake payload */
    public byte @NotNull [] handshakePayload() {
        return PmlNetHandshake.encode(localCapabilities);
    }

    /**
     * Handles an incoming handshake message and stores remote capabilities.
     */
    protected void handleHandshake(@NotNull NetworkMessage message) {
        NetworkCapabilities caps = PmlNetHandshake.decode(message.payload());
        Logger.get("NET/CORE").debug("handleHandshake side=" + message.side() + " channel=" + message.channelId() + " caps=" + caps);
        if (message.side() == NetworkSide.CLIENT) {
            // Client received server capabilities.
            this.serverCapabilities = caps;
            return;
        }
        // Server received client capabilities.
        Object sender = message.senderHandle().isPresent() ? message.senderHandle().get() : null;
        UUID uuid = message.senderUuid().isPresent() ? (UUID) message.senderUuid().get() : null;
        if (sender != null) peerCapabilitiesByHandle.put(System.identityHashCode(sender), caps);
        if (uuid != null) peerCapabilitiesByUuid.put(uuid, caps);
    }
}
