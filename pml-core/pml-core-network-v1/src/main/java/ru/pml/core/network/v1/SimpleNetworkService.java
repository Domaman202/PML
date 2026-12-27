package ru.pml.core.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.network.v1.NetworkHandler;
import ru.pml.api.network.v1.NetworkMessage;
import ru.pml.api.network.v1.NetworkService;
import ru.pml.api.network.v1.NetworkSide;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Base network service with local handler registry and dispatch helper.
 * Platform adapters may extend this and override send methods.
 */
public class SimpleNetworkService implements NetworkService {

    private final Map<String, NetworkHandler> handlers = new ConcurrentHashMap<String, NetworkHandler>();

    @Override
    public void register(@NotNull String channelId, @NotNull NetworkHandler handler) {
        String id = normalize(channelId);
        if (handler == null) throw new IllegalArgumentException("handler must not be null");
        handlers.put(id, handler);
    }

    @Override
    public boolean unregister(@NotNull String channelId) {
        if (channelId == null) return false;
        String id = channelId.trim();
        if (id.isEmpty()) return false;
        return handlers.remove(id) != null;
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("sendToPlayer is not supported by SimpleNetworkService");
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("broadcast is not supported by SimpleNetworkService");
    }

    @Override
    public void sendToServer(@NotNull String channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("sendToServer is not supported by SimpleNetworkService");
    }

    /**
     * Dispatches an incoming message to a registered handler.
     *
     * @return {@code true} if a handler was found and invoked
     */
    public boolean dispatchIncoming(@NotNull NetworkMessage message) {
        if (message == null) throw new IllegalArgumentException("message must not be null");
        NetworkHandler handler = handlers.get(normalize(message.channelId()));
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
    public boolean dispatchIncoming(@NotNull String channelId,
                                    byte @NotNull [] payload,
                                    @NotNull NetworkSide side) {
        return dispatchIncoming(SimpleNetworkMessage.incoming(channelId, payload, side));
    }

    /** @return registered handler for channel, or {@code null} */
    public NetworkHandler handler(@NotNull String channelId) {
        if (channelId == null) return null;
        return handlers.get(channelId.trim());
    }

    protected static @NotNull String normalize(@NotNull String channelId) {
        if (channelId == null) throw new IllegalArgumentException("channelId must not be null");
        String id = channelId.trim();
        if (id.isEmpty()) throw new IllegalArgumentException("channelId must not be empty");
        return id;
    }
}
