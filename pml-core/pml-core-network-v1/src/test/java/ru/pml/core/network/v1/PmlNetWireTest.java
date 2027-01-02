package ru.pml.core.network.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.base.Identifier;
import ru.pml.api.network.v1.NetworkMessage;
import ru.pml.api.network.v1.NetworkSide;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PmlNetWireTest {

    @Test
    void roundTrip() {
        byte[] wire = PmlNetWire.encode(Identifier.of("pml:ping"), "hello".getBytes(StandardCharsets.UTF_8));
        PmlNetWire.Decoded d = PmlNetWire.decode(wire);
        assertEquals(Identifier.of("pml:ping"), d.channel());
        assertEquals("hello", new String(d.payload(), StandardCharsets.UTF_8));
    }

    @Test
    void byteLayoutMatchesFabricFriendlyByteBufStyle() {
        // Fabric adapter writes: writeInt(chLen), writeBytes(chUtf8), writeInt(payloadLen), writeBytes(payload)
        // FriendlyByteBuf/Netty writeInt is big-endian 4 bytes (same as DataOutputStream/DataInput/ByteBuffer).
        byte[] ch = "pml:ping".getBytes(StandardCharsets.UTF_8);
        byte[] payload = "hello".getBytes(StandardCharsets.UTF_8);
        ByteBuffer expected = ByteBuffer.allocate(4 + ch.length + 4 + payload.length);
        expected.putInt(ch.length);
        expected.put(ch);
        expected.putInt(payload.length);
        expected.put(payload);

        byte[] wire = PmlNetWire.encode(Identifier.of("pml:ping"), payload);
        assertArrayEquals(expected.array(), wire);

        PmlNetWire.Decoded d = PmlNetWire.decode(expected.array());
        assertEquals(Identifier.of("pml:ping"), d.channel());
        assertArrayEquals(payload, d.payload());
    }

    @Test
    void decodedMessageCanBeDispatchedToRegisteredHandler() throws Exception {
        // Simulates Folia inbound path: raw wire bytes -> decode -> dispatchIncoming -> handler.
        byte[] wire = PmlNetWire.encode(Identifier.of("pml:hello"), "Steve".getBytes(StandardCharsets.UTF_8));
        PmlNetWire.Decoded d = PmlNetWire.decode(wire);

        SimpleNetworkService svc = new SimpleNetworkService();
        AtomicReference<NetworkMessage> got = new AtomicReference<NetworkMessage>();
        svc.register(d.channel(), got::set);

        boolean handled = svc.dispatchIncoming(new SimpleNetworkMessage(d.channel(), d.payload(), null, "player1", null, NetworkSide.SERVER));

        assertTrue(handled);
        assertNotNull(got.get());
        assertEquals(Identifier.of("pml:hello"), got.get().channelId());
        assertEquals("Steve", new String(got.get().payload(), StandardCharsets.UTF_8));
        assertEquals(NetworkSide.SERVER, got.get().side());
        assertEquals("player1", got.get().senderName().orElse(null));
    }
}
