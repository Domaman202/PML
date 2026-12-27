package ru.pml.core.config.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.config.v1.ConfigEntry;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.config.v1.ConfigSpec;
import ru.pml.api.config.v1.SimpleConfigSpec;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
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
        AutoCloseable sub = cfg.onReload(hooks::incrementAndGet);
        cfg.reload();

        assertEquals("2", cfg.getString("a", ""));
        assertEquals("x", cfg.getString("b", ""));
        assertEquals(1, hooks.get());

        sub.close();
        cfg.reload();
        assertEquals(1, hooks.get(), "hook should be unsubscribed");
    }

    @Test
    void specDefaultsAndTypedGetters() throws Exception {
        Path dir = Files.createTempDirectory("pml-config-spec");
        FileConfigFactory factory = new FileConfigFactory(dir);

        ConfigSpec spec = ConfigSpec.builder()
                .defineString("name", "pihta", "display name")
                .defineInt("count", 7, "count")
                .defineLong("max", 42L, "max")
                .defineBool("enabled", true, "enabled")
                .defineDouble("ratio", 1.5D, "ratio")
                .build();

        ConfigFactory.Config cfg = factory.config("app", spec);
        assertEquals("pihta", cfg.getString("name", null));
        assertEquals(7, cfg.getInt("count", 0));
        assertEquals(42L, cfg.getLong("max", 0L));
        assertTrue(cfg.getBool("enabled", false));
        assertEquals(1.5D, cfg.getDouble("ratio", 0.0D), 0.0001D);

        // existing values are not overwritten by spec defaults
        cfg.set("count", 9);
        cfg.save();
        ConfigFactory.Config cfg2 = factory.config("app", spec);
        assertEquals(9, cfg2.getInt("count", 0));
    }

    @Test
    void simpleConfigSpecAndEntryFactories() {
        ConfigEntry e = ConfigEntry.ofString("k", "v", "c");
        assertEquals("k", e.key());
        assertEquals(String.class, e.type());
        assertEquals("v", e.defaultValue());
        assertEquals("c", e.comment());

        SimpleConfigSpec spec = SimpleConfigSpec.of(
                ConfigEntry.ofInt("port", 8080, "port"),
                ConfigEntry.ofBool("debug", false, "debug")
        );
        assertNotNull(spec.entry("port"));
        assertEquals(Integer.valueOf(8080), spec.entry("port").defaultValue());
        assertEquals(Boolean.FALSE, spec.entry("debug").defaultValue());
        assertEquals(2, spec.entries().size());
    }

    @Test
    void stringListAndSetIfAbsent() throws Exception {
        Path dir = Files.createTempDirectory("pml-config-list");
        FileConfigFactory factory = new FileConfigFactory(dir);
        ConfigFactory.Config cfg = factory.config("lists");

        assertEquals(Collections.<String>emptyList(), cfg.getStringList("missing", null));
        assertEquals(Arrays.asList("a", "b"), cfg.getStringList("missing2", Arrays.asList("a", "b")));

        cfg.set("tags", " alpha, beta ;gamma\n delta ,, ; ");
        List<String> tags = cfg.getStringList("tags", null);
        assertEquals(Arrays.asList("alpha", "beta", "gamma", "delta"), tags);

        cfg.set("empty", "   ");
        assertEquals(Collections.<String>emptyList(), cfg.getStringList("empty", Arrays.asList("x")));

        assertTrue(cfg.setIfAbsent("newKey", "v1"));
        assertFalse(cfg.setIfAbsent("newKey", "v2"));
        assertEquals("v1", cfg.getString("newKey", null));

        // existing key from explicit set should not be replaced
        assertTrue(cfg.has("tags"));
        assertFalse(cfg.setIfAbsent("tags", "nope"));
    }

    @Test
    void reloadKeepsBehaviorAndValues() throws Exception {
        Path dir = Files.createTempDirectory("pml-config-reload");
        FileConfigFactory factory = new FileConfigFactory(dir);
        ConfigFactory.Config cfg = factory.config("live");
        cfg.set("x", "1");
        cfg.save();

        // mutate on disk
        Files.write(dir.resolve("live.properties"), "x=9\ny=hello\n".getBytes(StandardCharsets.UTF_8));
        cfg.reload();
        assertEquals(9, cfg.getInt("x", 0));
        assertEquals("hello", cfg.getString("y", ""));
        assertEquals("9", cfg.values().get("x"));
        assertTrue(cfg.keys().contains("y"));

        // reload when file removed clears values
        Files.delete(dir.resolve("live.properties"));
        cfg.reload();
        assertFalse(cfg.has("x"));
        assertTrue(cfg.values().isEmpty());
    }
}
