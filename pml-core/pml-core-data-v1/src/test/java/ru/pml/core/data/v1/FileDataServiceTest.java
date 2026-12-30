package ru.pml.core.data.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.base.Identifier;
import ru.pml.api.data.v1.DataCodecs;
import ru.pml.api.data.v1.DataKey;
import ru.pml.api.data.v1.PersistentDataContainer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FileDataServiceTest {
    @Test
    void persistsAndReloads() throws Exception {
        Path dir = Files.createTempDirectory("pml-data-test");
        FileDataService svc = new FileDataService(dir);
        DataKey<Integer> ENERGY = DataKey.of(Identifier.of("example", "energy"), DataCodecs.int32());
        DataKey<String> OWNER = DataKey.of(Identifier.of("example", "owner"), DataCodecs.string());

        PersistentDataContainer player = svc.player(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        player.set(ENERGY, Integer.valueOf(42));
        player.set(OWNER, "Domaman");
        assertEquals(42, player.getOrDefault(ENERGY, Integer.valueOf(0)).intValue());
        assertTrue(player.has(Identifier.of("example", "energy")));
        svc.flush();

        FileDataService svc2 = new FileDataService(dir);
        PersistentDataContainer player2 = svc2.player(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        assertEquals(42, player2.getOrDefault(ENERGY, Integer.valueOf(0)).intValue());
        assertEquals("Domaman", player2.getOrDefault(OWNER, ""));
        player2.remove(Identifier.of("example", "owner"));
        assertFalse(player2.has(Identifier.of("example", "owner")));
        svc2.flush();
    }

    @Test
    void worldAndCustomScopes() throws Exception {
        Path dir = Files.createTempDirectory("pml-data-test2");
        FileDataService svc = new FileDataService(dir);
        DataKey<java.util.List<String>> NAMES = DataKey.of(Identifier.of("example", "names"), DataCodecs.list(DataCodecs.string()));

        svc.world(Identifier.mc("overworld")).set(NAMES, Arrays.asList("a", "b"));
        svc.custom(Identifier.of("example", "machine"), "1,2,3").set(DataCodecsKey(), new byte[] {1,2,3});
        svc.flush();

        FileDataService svc2 = new FileDataService(dir);
        assertEquals(Arrays.asList("a", "b"), svc2.world(Identifier.mc("overworld")).getOrDefault(NAMES, Arrays.<String>asList()));
        assertArrayEquals(new byte[] {1,2,3}, svc2.custom(Identifier.of("example", "machine"), "1,2,3").getOrDefault(DataCodecsKey(), new byte[0]));
    }

    private static DataKey<byte[]> DataCodecsKey() {
        return DataKey.of(Identifier.of("example", "blob"), DataCodecs.bytes());
    }
}
