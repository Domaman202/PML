package ru.pml.core.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.config.v1.ConfigFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Реализация ConfigFactory из модуля pml-impl-config-v1. */
public final class FileConfigFactory implements ConfigFactory {

    private final Path dir;

    /**
     * Создаёт файловую фабрику конфигов.
     *
     * @param dir директория конфигов (не {@code null})
     */
    public FileConfigFactory(@NotNull Path dir) {
        if (dir == null) {
            throw new IllegalArgumentException("Config directory is required");
        }
        this.dir = dir;
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull Config config(@NotNull String name) {
        return new FileConfig(name);
    }

    private static String safeName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Config name is required");
        }
        String n = name.trim();
        if (n.indexOf('/') >= 0 || n.indexOf('\\') >= 0 || n.indexOf("..") >= 0 || n.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid config name: " + name);
        }
        return n;
    }

    /** Методы синхронизированы: @AnyThread, а save пишет в один файл. */
    private final class FileConfig implements Config {

        private final Path file;
        private final Properties props = new Properties();

        FileConfig(String name) {
            String n = safeName(name);
            this.file = dir.resolve(n + ".properties").normalize();
            Path base = dir.normalize();
            if (!this.file.startsWith(base)) {
                throw new IllegalArgumentException("Config escapes config dir: " + name);
            }
            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    props.load(in);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }

        private String safeKey(String key) {
            if (key == null || key.trim().isEmpty()) {
                throw new IllegalArgumentException("Config key is required");
            }
            return key;
        }

        @Override
        public synchronized @Nullable String getString(@NotNull String key, @Nullable String fallback) {
            safeKey(key);
            return props.getProperty(key, fallback);
        }

        @Override
        public synchronized int getInt(@NotNull String key, int fallback) {
            safeKey(key);
            String value = props.getProperty(key);
            if (value == null) {
                return fallback;
            }
            try {
                return Integer.parseInt(value.trim());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        @Override
        public synchronized boolean getBool(@NotNull String key, boolean fallback) {
            safeKey(key);
            String value = props.getProperty(key);
            return value == null ? fallback : Boolean.parseBoolean(value.trim());
        }

        @Override
        public synchronized boolean has(@NotNull String key) {
            safeKey(key);
            return props.containsKey(key);
        }

        @Override
        public synchronized void set(@NotNull String key, @Nullable Object value) {
            safeKey(key);
            if (value == null) {
                props.remove(key);
                return;
            }
            props.setProperty(key, String.valueOf(value));
        }

        @Override
        public synchronized void save() {
            try {
                Files.createDirectories(dir);
                try (OutputStream out = Files.newOutputStream(file)) {
                    props.store(out, "Pihta Mod Loader: " + file.getFileName());
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public synchronized void reload() {
            props.clear();
            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    props.load(in);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }

        @Override
        public synchronized @NotNull java.util.Map<String, String> values() {
            java.util.Map<String, String> out = new java.util.LinkedHashMap<String, String>();
            for (String name : props.stringPropertyNames()) {
                out.put(name, props.getProperty(name));
            }
            return java.util.Collections.unmodifiableMap(out);
        }
    }
}
