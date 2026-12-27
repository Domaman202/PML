package ru.pml.core.network.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.network.v1.NetworkMessage;
import ru.pml.api.network.v1.NetworkSide;
import ru.pml.api.network.v1.PayloadCodec;
import ru.pml.api.network.v1.Payloads;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SimpleNetworkServiceTest {

    @Test
    void registerDispatchUnregister() {
        SimpleNetworkService net = new SimpleNetworkService();
        AtomicReference<NetworkMessage> seen = new AtomicReference<NetworkMessage>();

        net.register("pml:test", message -> seen.set(message));

        byte[] payload = "hello".getBytes(StandardCharsets.UTF_8);
        boolean handled = net.dispatchIncoming("pml:test", payload, NetworkSide.SERVER);

        assertTrue(handled);
        assertNotNull(seen.get());
        assertEquals("pml:test", seen.get().channelId());
        assertArrayEquals(payload, seen.get().payload());
        assertEquals(NetworkSide.SERVER, seen.get().side());
        assertFalse(seen.get().senderHandle().isPresent());
        assertFalse(seen.get().senderName().isPresent());
        assertFalse(seen.get().senderUuid().isPresent());

        assertTrue(net.unregister("pml:test"));
        assertFalse(net.unregister("pml:test"));

        AtomicReference<NetworkMessage> seen2 = new AtomicReference<NetworkMessage>();
        net.register("pml:test", seen2::set);
        assertFalse(net.dispatchIncoming("pml:other", "x".getBytes(StandardCharsets.UTF_8), NetworkSide.CLIENT));
        assertNull(seen2.get());
    }

    @Test
    void dispatchIncomingFullMessage() {
        SimpleNetworkService net = new SimpleNetworkService();
        AtomicReference<NetworkMessage> seen = new AtomicReference<NetworkMessage>();
        net.register("pml:full", seen::set);

        UUID uuid = UUID.fromString("12345678-1234-1234-1234-123456789abc");
        Object sender = new Object();
        NetworkMessage msg = new SimpleNetworkMessage(
                "pml:full",
                new byte[] {1, 2, 3},
                sender,
                "Steve",
                uuid,
                NetworkSide.SERVER
        );

        assertTrue(net.dispatchIncoming(msg));
        NetworkMessage got = seen.get();
        assertNotNull(got);
        assertSame(sender, got.senderHandle().orElse(null));
        assertEquals("Steve", got.senderName().orElse(null));
        assertEquals(uuid, got.senderUuid().orElse(null));
        assertArrayEquals(new byte[] {1, 2, 3}, got.payload());
    }

    @Test
    void unregisterStopsDispatch() {
        SimpleNetworkService net = new SimpleNetworkService();
        final int[] calls = new int[] {0};
        net.register("pml:once", m -> calls[0]++);

        assertTrue(net.dispatchIncoming("pml:once", Payloads.empty(), NetworkSide.CLIENT));
        assertEquals(1, calls[0]);

        assertTrue(net.unregister("pml:once"));
        assertFalse(net.dispatchIncoming("pml:once", Payloads.empty(), NetworkSide.CLIENT));
        assertEquals(1, calls[0]);
    }

    @Test
    void payloadCodecHelper() throws Exception {
        PayloadCodec<String> utf8 = new PayloadCodec<String>() {
            @Override
            public byte[] encode(String value) {
                return Payloads.utf8(value);
            }

            @Override
            public String decode(byte[] payload) {
                return Payloads.utf8(payload);
            }
        };

        byte[] encoded = utf8.encode("привет");
        assertEquals("привет", utf8.decode(encoded));

        // round-trip through service dispatch
        SimpleNetworkService net = new SimpleNetworkService();
        AtomicReference<String> seen = new AtomicReference<String>();
        net.register("pml:chat", msg -> seen.set(utf8.decode(msg.payload())));

        assertTrue(net.dispatchIncoming("pml:chat", utf8.encode("ok"), NetworkSide.SERVER));
        assertEquals("ok", seen.get());
    }

    @Test
    void payloadsCopyIsDefensive() {
        byte[] src = new byte[] {9, 8};
        byte[] copy = Payloads.copy(src);
        assertArrayEquals(src, copy);
        src[0] = 1;
        assertEquals(9, copy[0]);

        SimpleNetworkMessage msg = SimpleNetworkMessage.incoming("pml:x", copy, NetworkSide.CLIENT);
        copy[1] = 7;
        assertEquals(8, msg.payload()[1]);
        byte[] out = msg.payload();
        out[0] = 0;
        assertEquals(9, msg.payload()[0]);
    }

    @Test
    void sendMethodsUnsupportedByBase() {
        SimpleNetworkService net = new SimpleNetworkService();
        assertThrows(UnsupportedOperationException.class,
                () -> net.sendToPlayer(new Object(), "pml:x", Payloads.empty()));
        assertThrows(UnsupportedOperationException.class,
                () -> net.broadcast("pml:x", Payloads.empty()));
        assertThrows(UnsupportedOperationException.class,
                () -> net.sendToServer("pml:x", Payloads.empty()));
    }

    @Test
    void registerValidation() {
        SimpleNetworkService net = new SimpleNetworkService();
        assertThrows(IllegalArgumentException.class, () -> net.register("", m -> { }));
        assertThrows(IllegalArgumentException.class, () -> net.register("pml:x", null));
        assertThrows(IllegalArgumentException.class, () -> net.dispatchIncoming(" ", Payloads.empty(), NetworkSide.CLIENT));
    }
}
