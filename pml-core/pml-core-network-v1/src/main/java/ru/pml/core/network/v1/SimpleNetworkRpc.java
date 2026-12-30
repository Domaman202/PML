package ru.pml.core.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.network.v1.NetworkMessage;
import ru.pml.api.network.v1.NetworkService;
import ru.pml.api.network.v1.PayloadCodec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Простой request/response helper поверх {@link NetworkService}.
 *
 * <p>Envelope (payload-level): [byte kind][long requestId][int len][bytes].</p>
 */
public final class SimpleNetworkRpc implements AutoCloseable {
    private static final byte KIND_REQUEST = 1;
    private static final byte KIND_RESPONSE = 2;
    private static final byte KIND_ERROR = 3;

    private final NetworkService net;
    private final AtomicLong ids = new AtomicLong(1L);
    private final ConcurrentMap<Long, CompletableFuture<byte[]>> pending = new ConcurrentHashMap<Long, CompletableFuture<byte[]>>();
    private final ScheduledExecutorService scheduler;

    public SimpleNetworkRpc(@NotNull NetworkService net) {
        this(net, Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "pml-net-rpc");
            t.setDaemon(true);
            return t;
        }));
    }

    public SimpleNetworkRpc(@NotNull NetworkService net, @NotNull ScheduledExecutorService scheduler) {
        this.net = Objects.requireNonNull(net, "net");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    /** Регистрирует обработчик запросов (server/client side в зависимости от канала). */
    public <Req, Res> void registerHandler(@NotNull final Identifier channel,
                                           @NotNull final PayloadCodec<Req> reqCodec,
                                           @NotNull final PayloadCodec<Res> resCodec,
                                           @NotNull final RequestHandler<Req, Res> handler) {
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(reqCodec, "reqCodec");
        Objects.requireNonNull(resCodec, "resCodec");
        Objects.requireNonNull(handler, "handler");
        net.register(channel, (NetworkMessage msg) -> {
            Envelope env = decode(msg.payload());
            if (env.kind != KIND_REQUEST) {
                if (env.kind == KIND_RESPONSE) completePending(env);
                else if (env.kind == KIND_ERROR) failPending(env);
                return;
            }
            try {
                Req req = reqCodec.decode(env.payload);
                Res res = handler.handle(msg, req);
                if (res == null) throw new IllegalArgumentException("RPC handler returned null response");
                byte[] responsePayload = resCodec.encode(res);
                sendEnvelope(msg, channel, new Envelope(KIND_RESPONSE, env.requestId, responsePayload));
            } catch (Throwable t) {
                sendEnvelope(msg, channel, new Envelope(KIND_ERROR, env.requestId, PayloadsUtf8.encode(String.valueOf(t.getMessage()))));
            }
        });
    }

    /** Отправляет запрос игроку (server-side) и ждёт ответ. */
    public <Req, Res> @NotNull CompletableFuture<Res> requestPlayer(@NotNull Object playerHandle,
                                                                   @NotNull Identifier channel,
                                                                   @NotNull PayloadCodec<Req> reqCodec,
                                                                   @NotNull PayloadCodec<Res> resCodec,
                                                                   @NotNull Req request,
                                                                   long timeout,
                                                                   @NotNull TimeUnit unit) {
        Objects.requireNonNull(unit, "unit");
        long id = ids.getAndIncrement();
        CompletableFuture<byte[]> raw = new CompletableFuture<byte[]>();
        pending.put(Long.valueOf(id), raw);
        scheduler.schedule(() -> {
            CompletableFuture<byte[]> f = pending.remove(Long.valueOf(id));
            if (f != null && !f.isDone()) f.completeExceptionally(new TimeoutException("RPC timeout: " + channel));
        }, Math.max(1L, timeout), unit);
        try {
            net.sendToPlayer(playerHandle, channel, encode(new Envelope(KIND_REQUEST, id, reqCodec.encode(request))));
        } catch (Throwable t) {
            pending.remove(Long.valueOf(id));
            raw.completeExceptionally(t);
        }
        return raw.thenApply(bytes -> {
            try { return resCodec.decode(bytes); }
            catch (RuntimeException e) { throw e; }
            catch (Exception e) { throw new RuntimeException(e); }
        });
    }

    /** Отправляет запрос на сервер (client-side) и ждёт ответ. */
    public <Req, Res> @NotNull CompletableFuture<Res> requestServer(@NotNull Identifier channel,
                                                                    @NotNull PayloadCodec<Req> reqCodec,
                                                                    @NotNull PayloadCodec<Res> resCodec,
                                                                    @NotNull Req request,
                                                                    long timeout,
                                                                    @NotNull TimeUnit unit) {
        Objects.requireNonNull(unit, "unit");
        long id = ids.getAndIncrement();
        CompletableFuture<byte[]> raw = new CompletableFuture<byte[]>();
        pending.put(Long.valueOf(id), raw);
        scheduler.schedule(() -> {
            CompletableFuture<byte[]> f = pending.remove(Long.valueOf(id));
            if (f != null && !f.isDone()) f.completeExceptionally(new TimeoutException("RPC timeout: " + channel));
        }, Math.max(1L, timeout), unit);
        try {
            net.sendToServer(channel, encode(new Envelope(KIND_REQUEST, id, reqCodec.encode(request))));
        } catch (Throwable t) {
            pending.remove(Long.valueOf(id));
            raw.completeExceptionally(t);
        }
        return raw.thenApply(bytes -> {
            try { return resCodec.decode(bytes); }
            catch (RuntimeException e) { throw e; }
            catch (Exception e) { throw new RuntimeException(e); }
        });
    }

    private void completePending(Envelope env) {
        CompletableFuture<byte[]> f = pending.remove(Long.valueOf(env.requestId));
        if (f != null) f.complete(env.payload);
    }

    private void failPending(Envelope env) {
        CompletableFuture<byte[]> f = pending.remove(Long.valueOf(env.requestId));
        if (f != null) f.completeExceptionally(new RuntimeException(PayloadsUtf8.decode(env.payload)));
    }

    /** Останавливает таймаут-планировщик и завершает ожидающие запросы ошибкой. */
    @Override
    public void close() {
        scheduler.shutdownNow();
        for (java.util.Map.Entry<Long, CompletableFuture<byte[]>> e : pending.entrySet()) {
            CompletableFuture<byte[]> f = pending.remove(e.getKey());
            if (f != null && !f.isDone()) f.completeExceptionally(new IllegalStateException("RPC closed"));
        }
    }

    private void sendEnvelope(NetworkMessage msg, Identifier channel, Envelope env) {
        try {
            if (msg.side() == ru.pml.api.network.v1.NetworkSide.SERVER) {
                // got request on server -> respond to sender player
                Object sender = msg.senderHandle().orElse(null);
                if (sender != null) net.sendToPlayer(sender, channel, encode(env));
            } else {
                net.sendToServer(channel, encode(env));
            }
        } catch (Throwable ignored) {
            // response send failure is terminal for requester (timeout will fire)
        }
    }

    private static Envelope decode(byte[] payload) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload));
            byte kind = in.readByte();
            long requestId = in.readLong();
            int len = in.readInt();
            if (len < 0) throw new IOException("Negative envelope length: " + len);
            byte[] body = new byte[len];
            in.readFully(body);
            return new Envelope(kind, requestId, body);
        } catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new RuntimeException("Invalid RPC envelope", e); }
    }

    private static byte[] encode(Envelope env) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream(env.payload.length + 13);
            DataOutputStream out = new DataOutputStream(baos);
            out.writeByte(env.kind);
            out.writeLong(env.requestId);
            out.writeInt(env.payload.length);
            out.write(env.payload);
            out.flush();
            return baos.toByteArray();
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    public interface RequestHandler<Req, Res> {
        @NotNull Res handle(@NotNull NetworkMessage message, @NotNull Req request) throws Exception;
    }

    private static final class Envelope {
        final byte kind;
        final long requestId;
        final byte[] payload;
        Envelope(byte kind, long requestId, byte[] payload) { this.kind = kind; this.requestId = requestId; this.payload = payload == null ? new byte[0] : payload; }
    }

    private static final class PayloadsUtf8 {
        static byte[] encode(String s) { return s == null ? new byte[0] : s.getBytes(java.nio.charset.StandardCharsets.UTF_8); }
        static String decode(byte[] b) { return b == null ? "" : new String(b, java.nio.charset.StandardCharsets.UTF_8); }
    }
}
