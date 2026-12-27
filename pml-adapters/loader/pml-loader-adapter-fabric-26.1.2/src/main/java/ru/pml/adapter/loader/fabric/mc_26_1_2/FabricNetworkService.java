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
import ru.pml.core.network.v1.SimpleNetworkMessage;
import ru.pml.core.network.v1.SimpleNetworkService;

import java.util.function.Supplier;

final class FabricNetworkService extends SimpleNetworkService {
    private final Supplier<net.minecraft.server.MinecraftServer> server;

    static final CustomPacketPayload.Type<PmlNetPayload> TYPE = new CustomPacketPayload.Type<PmlNetPayload>(Identifier.fromNamespaceAndPath("pml", "net"));
    static final StreamCodec<RegistryFriendlyByteBuf, PmlNetPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeUtf(payload.channel());
                buf.writeByteArray(payload.data());
            },
            buf -> new PmlNetPayload(buf.readUtf(32767), buf.readByteArray())
    );

    private volatile boolean initialized;

    FabricNetworkService(Supplier<net.minecraft.server.MinecraftServer> server) {
        this.server = server;
    }

    synchronized void initServerSide() {
        if (initialized) return;
        initialized = true;
        try {
            PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
        } catch (Throwable ignored) {
            // may already be registered
        }
        try {
            PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
        } catch (Throwable ignored) {
        }
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
            final ServerPlayer player = context.player();
            final String channel = payload.channel();
            final byte[] data = payload.data();
            context.server().execute(() -> dispatchIncoming(new SimpleNetworkMessage(channel, data, player, player.getGameProfile().name(), player.getUUID(), NetworkSide.SERVER)));
        });
    }

    @Override
    public void sendToPlayer(@NotNull Object playerHandle, @NotNull String channelId, byte @NotNull [] payload) {
        if (!(playerHandle instanceof ServerPlayer)) throw new IllegalArgumentException("Expected ServerPlayer handle");
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        ServerPlayNetworking.send((ServerPlayer) playerHandle, new PmlNetPayload(channelId, payload.clone()));
    }

    @Override
    public void broadcast(@NotNull String channelId, byte @NotNull [] payload) {
        if (payload == null) throw new IllegalArgumentException("payload must not be null");
        net.minecraft.server.MinecraftServer s = server.get();
        if (s == null) throw new IllegalStateException("Server is not available yet");
        PmlNetPayload p = new PmlNetPayload(channelId, payload.clone());
        for (ServerPlayer player : s.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, p);
        }
    }

    public record PmlNetPayload(String channel, byte[] data) implements CustomPacketPayload {
        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
