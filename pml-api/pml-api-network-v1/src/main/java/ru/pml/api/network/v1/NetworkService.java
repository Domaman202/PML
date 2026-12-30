package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Cross-platform networking abstraction (identifier-based channels).
 *
 * <p>Контракт потока/жизненного цикла:
 * <ul>
 *   <li>Обработчики вызываются адаптером после получения payload. На server-side обработчики должны вызываться
 *   в безопасном контексте платформы (для Folia — scheduler игрока/региона; для Fabric — server thread).</li>
 *   <li>Handshake (канал {@code pml:handshake}) используется для обмена {@link NetworkCapabilities}.
 *   Peer/server capabilities становятся доступны только после успешного handshake.</li>
 *   <li>При disconnect/переподключении capabilities считаются устаревшими и должны очищаться/обновляться
 *   следующим handshake (адаптер отвечает за очистку stale state).</li>
 *   <li>send* методы могут маршалиться адаптером на нужный поток; не рассчитывайте на синхронную доставку.</li>
 * </ul></p>
 *
 * <p>Ошибки/ограничения:
 * <ul>
 *   <li>Если операция не поддерживается реализацией/стороной, метод бросает {@link UnsupportedOperationException}.</li>
 *   <li>Невалидные аргументы (null/пустой канал и т.п.) -> {@link IllegalArgumentException}.</li>
 *   <li>Ошибки кодирования/транспорта могут быть проброшены как {@link RuntimeException}.</li>
 * </ul></p>
 */
@Stable
public interface NetworkService {

    static @NotNull NetworkService of(@NotNull PlatformContext ctx) {
        return ctx.service(NetworkService.class);
    }

    static @NotNull Optional<NetworkService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(NetworkService.class);
    }

    /**
     * Registers a handler for a logical channel (replaces existing).
     * @throws IllegalArgumentException если аргументы невалидны
     */
    void register(@NotNull Identifier channelId, @NotNull NetworkHandler handler);

    /**
     * Unregisters a channel handler.
     * @return {@code true} if a handler was removed
     */
    boolean unregister(@NotNull Identifier channelId);

    /**
     * Sends a payload to a specific player (server-side).
     * @throws UnsupportedOperationException если server-side отправка не поддерживается
     * @throws IllegalArgumentException если аргументы невалидны
     */
    void sendToPlayer(@NotNull Object playerHandle, @NotNull Identifier channelId, byte @NotNull [] payload);

    /**
     * Broadcasts a payload to connected players (server-side).
     * @throws UnsupportedOperationException если broadcast не поддерживается
     * @throws IllegalArgumentException если аргументы невалидны
     */
    void broadcast(@NotNull Identifier channelId, byte @NotNull [] payload);

    /**
     * Sends a payload to the server (client-side).
     * @throws UnsupportedOperationException если client-side отправка не поддерживается
     * @throws IllegalArgumentException если аргументы невалидны
     */
    default void sendToServer(@NotNull Identifier channelId, byte @NotNull [] payload) {
        throw new UnsupportedOperationException("sendToServer is not supported on this side/implementation");
    }

    /**
     * Returns local capabilities announced during handshake.
     */
    default @NotNull NetworkCapabilities localCapabilities() {
        return NetworkCapabilities.empty();
    }

    /**
     * Returns capabilities received from a remote peer (server-side: player).
     */
    default @NotNull Optional<NetworkCapabilities> peerCapabilities(@NotNull Object playerHandle) {
        return Optional.empty();
    }

    /**
     * Returns capabilities received from server (client-side).
     */
    default @NotNull Optional<NetworkCapabilities> serverCapabilities() {
        return Optional.empty();
    }

    /** Best-effort проверка: peer объявил канал в handshake capabilities. */
    default boolean canSendToPlayer(@NotNull Object playerHandle, @NotNull Identifier channelId) {
        if (channelId == null) return false;
        Optional<NetworkCapabilities> caps = peerCapabilities(playerHandle);
        return caps.isPresent() && caps.get().has(channelId.toString());
    }

    /** Best-effort проверка: сервер объявил канал в handshake capabilities. */
    default boolean canSendToServer(@NotNull Identifier channelId) {
        if (channelId == null) return false;
        Optional<NetworkCapabilities> caps = serverCapabilities();
        return caps.isPresent() && caps.get().has(channelId.toString());
    }

    /**
     * Регистрирует типизированный обработчик канала.
     */
    default <T> void register(@NotNull Identifier channelId,
                              @NotNull PayloadCodec<T> codec,
                              @NotNull TypedNetworkHandler<T> handler) {
        if (codec == null) throw new IllegalArgumentException("codec must not be null");
        if (handler == null) throw new IllegalArgumentException("handler must not be null");
        final PayloadCodec<T> c = codec;
        final TypedNetworkHandler<T> h = handler;
        register(channelId, new NetworkHandler() {
            @Override
            public void onMessage(@NotNull NetworkMessage message) throws Exception {
                T value = c.decode(message.payload());
                if (value == null) throw new IllegalArgumentException("codec.decode returned null");
                h.onMessage(message, value);
            }
        });
    }

    /**
     * Отправляет типизированный payload игроку.
     */
    default <T> void sendToPlayer(@NotNull Object playerHandle,
                                  @NotNull Identifier channelId,
                                  @NotNull PayloadCodec<T> codec,
                                  @NotNull T value) {
        if (codec == null) throw new IllegalArgumentException("codec must not be null");
        try {
            sendToPlayer(playerHandle, channelId, codec.encode(value));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to encode network payload for channel '" + channelId + "'", e);
        }
    }

    /**
     * Отправляет типизированный payload всем игрокам.
     */
    default <T> void broadcast(@NotNull Identifier channelId,
                               @NotNull PayloadCodec<T> codec,
                               @NotNull T value) {
        if (codec == null) throw new IllegalArgumentException("codec must not be null");
        try {
            broadcast(channelId, codec.encode(value));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to encode network payload for channel '" + channelId + "'", e);
        }
    }

    /**
     * Отправляет типизированный payload на сервер (client-side).
     */
    default <T> void sendToServer(@NotNull Identifier channelId,
                                  @NotNull PayloadCodec<T> codec,
                                  @NotNull T value) {
        if (codec == null) throw new IllegalArgumentException("codec must not be null");
        try {
            sendToServer(channelId, codec.encode(value));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to encode network payload for channel '" + channelId + "'", e);
        }
    }

    /** Регистрирует типизированный канал. */
    default <T> void register(@NotNull NetworkChannel<T> channel, @NotNull TypedNetworkHandler<T> handler) {
        if (channel == null) throw new IllegalArgumentException("channel must not be null");
        register(channel.id(), channel.codec(), handler);
    }

    /** Отправляет payload по типизированному каналу игроку. */
    default <T> void sendToPlayer(@NotNull Object playerHandle, @NotNull NetworkChannel<T> channel, @NotNull T value) {
        if (channel == null) throw new IllegalArgumentException("channel must not be null");
        if (!channel.direction().canSendToClient()) {
            throw new IllegalArgumentException("Channel is not server->client: " + channel);
        }
        sendToPlayer(playerHandle, channel.id(), channel.codec(), value);
    }

    /** Broadcast payload по типизированному каналу. */
    default <T> void broadcast(@NotNull NetworkChannel<T> channel, @NotNull T value) {
        if (channel == null) throw new IllegalArgumentException("channel must not be null");
        if (!channel.direction().canSendToClient()) {
            throw new IllegalArgumentException("Channel is not server->client: " + channel);
        }
        broadcast(channel.id(), channel.codec(), value);
    }

    /** Отправляет payload по типизированному каналу на сервер (client-side). */
    default <T> void sendToServer(@NotNull NetworkChannel<T> channel, @NotNull T value) {
        if (channel == null) throw new IllegalArgumentException("channel must not be null");
        if (!channel.direction().canSendToServer()) {
            throw new IllegalArgumentException("Channel is not client->server: " + channel);
        }
        sendToServer(channel.id(), channel.codec(), value);
    }
}
