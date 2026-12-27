package ru.pml.core.config.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.config.v1.ConfigFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class FileConfigFactoryTest {
    @Test
    void listsReloadsAndHooks() throws Exception {
        Path dir = Files.createTempDirectory("pml-config-test");
        FileConfigFactory factory = new FileConfigFactory(dir);
        ConfigFactory.Config cfg = factory.config("demo");
        cfg.set("a", "1");
        cfg.save();

        Set<String> names = factory.names();
        assertTrue(names.contains("demo"));
        assertTrue(cfg.keys().contains("a"));
        assertTrue(cfg.path().endsWith("demo.properties"));

        Files.write(dir.resolve("demo.properties"), "a=2\nb=x\n".getBytes(StandardCharsets.UTF_8));
        AtomicInteger hooks = new AtomicInteger();
        cfg.onReload(hooks::incrementAndGet);
        cfg.reload();

        assertEquals("2", cfg.getString("a", ""));
        assertEquals("x", cfg.getString("b", ""));
        assertEquals(1, hooks.get());
    }
}
