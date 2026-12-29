package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.network.v1.NetworkSide;
import ru.pml.core.network.v1.PmlNetWire;
import ru.pml.core.network.v1.SimpleNetworkMessage;
import ru.pml.core.network.v1.SimpleNetworkService;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.nio.charset.StandardCharsets;

final class FabricNetworkService extends SimpleNetworkService {
    private static final ru.pml.loader.api.Logger LOG = ru.pml.loader.api.Logger.get("NET/FABRIC");
    private static final ru.pml.loader.api.Logger CLIENT_LOG = ru.pml.loader.api.Logger.get("NET/FABRIC-CLIENT");
    private final Supplier<net.minecraft.server.MinecraftServer> server;

    // Wire-compatible with Folia adapter: single channel pml:net and payload
    // [int channelUtf8Len][channelUtf8Bytes][int payloadLen][payloadBytes] (see PmlNetWire).
    static final CustomPacketPayload.Type<PmlNetPayload> TYPE =
            new CustomPacketPayload.Type<PmlNetPayload>(Identifier.parse(PmlNetWire.WIRE_CHANNEL));
    static final StreamCodec<RegistryFriendlyByteBuf, PmlNetPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                byte[] ch = payload.channel().getBytes(StandardCharsets.UTF_8);
                byte[] data = payload.data();
                buf.writeInt(ch.length);
                buf.writeBytes(ch);
                buf.writeInt(data.length);
                buf.writeBytes(data);
            },
            buf -> {
                int chLen = buf.readInt();
                if (chLen < 0 || chLen > 32767) throw new IllegalArgumentException("Bad channel length: " + chLen);
                byte[] ch = new byte[chLen];
                buf.readBytes(ch);
                int dataLen = buf.readInt();
                if (dataLen < 0) throw new IllegalArgumentException("Bad payload length: " + dataLen);
                byte[] data = new byte[dataLen];
                buf.readBytes(data);
                return new PmlNetPayload(new String(ch, StandardCharsets.UTF_8), data);
            }
    );

    private volatile boolean serverInitialized;
    private volatile boolean clientInitialized;

    FabricNetworkService(Supplier<net.minecraft.server.MinecraftServer> server) {
        this.server = server;
    }

    synchronized void initServerSide() {
        if (serverInitialized) return;
        serverInitialized = true;
        registerPayloadTypes();
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
            final ServerPlayer player = context.player();
            final String channel = payload.channel();
            final byte[] data = payload.data();
            context.server().execute(() -> {
                boolean consumedHandshake = PmlNetWire.HANDSHAKE_CHANNEL.equals(channel);
                boolean knownBefore = consumedHandshake && peerCapabilities(player.getUUID()).isPresent();
                dispatchIncoming(new SimpleNetworkMessage(channel, data, player, player.getGameProfile().name(), player.getUUID(), NetworkSide.SERVER));
                if (consumedHandshake && !knownBefore) {
                    // Two-way exchange: respond with server capabilities once.
                    try { sendHandshakeToPlayer(player); } catch (Throwable ignored) {}
                }
            });
        });
        try {
            net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
                try { sendHandshakeToPlayer(handler.player); } catch (Throwable ignored) {}
            });
            net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
                try { clearPeerCapabilities(handler.player, handler.player.getUUID()); } catch (Throwable ignored) {}
            });
        } catch (Throwable t) {
            ru.pml.loader.api.Logger.get("NET").info("Fabric handshake hooks not fully registered: " + t);
        }
        ru.pml.loader.api.Logger.get("NET").info("Fabric server network initialized (wire=" + PmlNetWire.WIRE_CHANNEL + ")");
    }

    synchronized void initClientSide() {
        if (clientInitialized) return;
        clientInitialized = true;
        registerPayloadTypes();
        ClientNet.init(this);
        ru.pml.loader.api.Logger.get("NET").info("Fabric client network initialized (wire=" + PmlNetWire.WIRE_CHANNEL + ")");
    }

    private static synchronized void registerPayloadTypes() {
        try { PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC); } catch (Throwable ignored) {}
        try { PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC); } catch (Throwable ignored) {}
    }

    private void sendHandshakeToPlayer(@NotNull ServerPlayer player) {
        sendToPlayer(player, PmlNetWire.HANDSHAKE_CHANNEL, handshakePayload());
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof ServerPlayer)) throw new IllegalArgumentException("Expected ServerPlayer handle");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ServerPlayNetworking.send((ServerPlayer) playerHandle, new PmlNetPayload(channelId, payload.clone()));
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        net.minecraft.server.MinecraftServer s = server.get();
        if (s == null) throw new IllegalStateException("Server is not available yet");
        PmlNetPayload p = new PmlNetPayload(channelId, payload.clone());
        for (ServerPlayer player : s.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, p);
        }
    }

    @Override
    public void sendToServer(@NotNull String channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        if (channelId == null || channelId.trim().isEmpty()) throw new IllegalArgumentException("channelId must not be blank");
        ClientNet.sendToServer(new PmlNetPayload(channelId, payload.clone()));
    }

    @Override
    public @NotNull Optional<ru.pml.api.network.v1.NetworkCapabilities> peerCapabilities(@NotNull Object playerHandle) {
        if (playerHandle instanceof ServerPlayer) {
            UUID id = ((ServerPlayer) playerHandle).getUUID();
            Optional<ru.pml.api.network.v1.NetworkCapabilities> byUuid = super.peerCapabilities(id);
            if (byUuid.isPresent()) return byUuid;
        }
        if (playerHandle instanceof net.minecraft.commands.CommandSourceStack) {
            try {
                ServerPlayer p = ((net.minecraft.commands.CommandSourceStack) playerHandle).getPlayer();
                if (p != null) {
                    Optional<ru.pml.api.network.v1.NetworkCapabilities> byUuid = super.peerCapabilities(p.getUUID());
                    if (byUuid.isPresent()) return byUuid;
                }
            } catch (Throwable ignored) {
            }
        }
        return super.peerCapabilities(playerHandle);
    }

    public record PmlNetPayload(String channel, byte[] data) implements CustomPacketPayload {
        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Isolated client-only networking calls to avoid loading client classes on dedicated server.
     */
    private static final class ClientNet {
        private ClientNet() {}

        static void init(final FabricNetworkService service) {
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
                final String channel = payload.channel();
                final byte[] data = payload.data();
                CLIENT_LOG.info("Received packet channel=" + channel);
                context.client().execute(() -> {
                    boolean hadServerCaps = service.serverCapabilities().isPresent();
                    service.dispatchIncoming(new SimpleNetworkMessage(channel, data, null, "server", null, NetworkSide.CLIENT));
                    // If server sent handshake, reply once to complete two-way exchange.
                    if (PmlNetWire.HANDSHAKE_CHANNEL.equals(channel) && !hadServerCaps) {
                        CLIENT_LOG.info("Got server handshake, replying");
                        try { sendToServer(new PmlNetPayload(PmlNetWire.HANDSHAKE_CHANNEL, service.handshakePayload())); } catch (Throwable ignored) {}
                    }
                });
            });
            try {
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
                    try { sendToServer(new PmlNetPayload(PmlNetWire.HANDSHAKE_CHANNEL, service.handshakePayload())); } catch (Throwable ignored) {}
                });
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
                    // Clear cached server caps on disconnect; next JOIN/handshake refreshes them.
                    try { service.clearServerCapabilities(); } catch (Throwable ignored) {}
                });
            } catch (Throwable t) {
                ru.pml.loader.api.Logger.get("NET").info("Fabric client handshake hooks not fully registered: " + t);
            }
        }

        static void sendToServer(PmlNetPayload payload) {
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(payload);
        }
    }
}
