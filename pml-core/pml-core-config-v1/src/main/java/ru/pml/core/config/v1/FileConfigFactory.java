package ru.pml.core.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.lifecycle.v1.ConfigEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.config.v1.ConfigReloadEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;

/** Реализация ConfigFactory из модуля pml-impl-config-v1. */
public final class FileConfigFactory implements ConfigFactory {

    private static final java.util.concurrent.ScheduledExecutorService WATCH_EXECUTOR =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(new java.util.concurrent.ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "pml-config-watch");
                    t.setDaemon(true);
                    return t;
                }
            });

    private final Path dir;
    private final @Nullable EventBus eventBus;

    /**
     * Создаёт файловую фабрику конфигов.
     *
     * @param dir директория конфигов (не {@code null})
     */
    public FileConfigFactory(@NotNull Path dir) {
        this(dir, null);
    }

    /**
     * Создаёт файловую фабрику конфигов.
     *
     * @param dir директория конфигов (не {@code null})
     * @param eventBus шина событий для ConfigEvents.Reload (может быть {@code null})
     */
    public FileConfigFactory(@NotNull Path dir, @Nullable EventBus eventBus) {
        if (dir == null) {
            throw new IllegalArgumentException("Config directory is required");
        }
        this.dir = dir;
        this.eventBus = eventBus;
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull Config config(@NotNull String name) {
        return new FileConfig(name);
    }

    @Override
    public @NotNull Config config(@NotNull String name, @Nullable ru.pml.api.config.v1.ConfigSchema schema) {
        FileConfig cfg = new FileConfig(name);
        if (schema != null) {
            cfg.setSchema(schema);
            ru.pml.api.config.v1.ConfigValidation v = schema.apply(cfg);
            if (v != null && !v.isOk()) {
                System.out.println("[PML][WARN][Config] " + cfg.name() + " validation: " + v.errors());
            }
            if (eventBus != null && v != null) {
                try { eventBus.post(new ru.pml.api.lifecycle.v1.ConfigEvents.Validation(cfg.name(), cfg.path(), v.errors())); } catch (Throwable ignored) {}
            }
            cfg.save();
        }
        return cfg;
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull Set<String> names() {
        if (!Files.isDirectory(dir)) {
            return Collections.emptySet();
        }
        Set<String> out = new LinkedHashSet<String>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .map(path -> path.getFileName() == null ? null : path.getFileName().toString())
                    .filter(name -> name != null && name.endsWith(".properties"))
                    .map(name -> name.substring(0, name.length() - ".properties".length()))
                    .filter(name -> !name.trim().isEmpty())
                    .sorted()
                    .forEach(out::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableSet(out);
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

        private final String name;
        private final Path file;
        private final Properties props = new Properties();
        private final List<Runnable> reloadListeners = new CopyOnWriteArrayList<Runnable>();
        private final List<Consumer<ConfigReloadEvent>> beforeReloadListeners = new CopyOnWriteArrayList<Consumer<ConfigReloadEvent>>();
        private final List<Consumer<ConfigReloadEvent>> afterReloadListeners = new CopyOnWriteArrayList<Consumer<ConfigReloadEvent>>();
        private volatile java.util.concurrent.ScheduledFuture<?> watchTask;
        private volatile String lastKnownHash = null;
        private volatile ru.pml.api.config.v1.ConfigSchema schema;

        FileConfig(String name) {
            String n = safeName(name);
            this.name = n;
            this.file = resolveConfigFile(n);
            Path base = dir.normalize();
            if (!this.file.startsWith(base)) {
                throw new IllegalArgumentException("Config escapes config dir: " + name);
            }
            if (Files.exists(file)) {
                try {
                    loadFromFile();
                    lastKnownHash = hashBytes(readBytes(file));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            } else {
                lastKnownHash = hashMissing();
            }
        }

        private Path resolveConfigFile(String n) {
            Path props = dir.resolve(n + ".properties").normalize();
            if (Files.exists(props)) return props;
            String[] exts = new String[] {".yml", ".yaml", ".json", ".toml"};
            for (String ext : exts) {
                Path p = dir.resolve(n + ext).normalize();
                if (Files.exists(p)) return p;
            }
            return props;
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
        public synchronized @NotNull java.util.List<String> getStringList(@NotNull String key, @Nullable java.util.List<String> fallback) {
            safeKey(key);
            String value = props.getProperty(key);
            if (value == null) {
                return fallback == null ? java.util.Collections.<String>emptyList()
                        : java.util.Collections.unmodifiableList(new java.util.ArrayList<String>(fallback));
            }
            String trimmed = value.trim();
            if (trimmed.isEmpty()) {
                return java.util.Collections.emptyList();
            }
            String[] parts = trimmed.split("[,;\\n\\r]+");
            java.util.List<String> out = new java.util.ArrayList<String>(parts.length);
            for (String part : parts) {
                if (part == null) continue;
                String item = part.trim();
                if (!item.isEmpty()) {
                    out.add(item);
                }
            }
            return java.util.Collections.unmodifiableList(out);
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
        public synchronized boolean setIfAbsent(@NotNull String key, @Nullable Object value) {
            safeKey(key);
            if (props.containsKey(key)) {
                return false;
            }
            if (value == null) {
                props.remove(key);
            } else {
                props.setProperty(key, String.valueOf(value));
            }
            return true;
        }

        @Override
        public synchronized void save() {
            try {
                Files.createDirectories(dir);
                if ("properties".equals(ConfigFormats.detectFormat(file))) {
                    try (OutputStream out = Files.newOutputStream(file)) {
                        props.store(out, "Pihta Mod Loader: " + file.getFileName());
                    }
                } else {
                    ConfigFormats.write(file, values());
                }
                // Avoid self-triggering watcher due to our own save.
                lastKnownHash = hashBytes(readBytes(file));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public synchronized void reload() {
            java.util.Map<String, String> before = values();
            // before event
            ConfigReloadEvent beforeEvent = new ConfigReloadEvent(name, before, before, true);
            for (Consumer<ConfigReloadEvent> l : beforeReloadListeners) {
                try { l.accept(beforeEvent); } catch (Throwable ignored) { }
            }

            props.clear();
            byte[] bytes = null;
            if (Files.exists(file)) {
                try {
                    loadFromFile();
                    bytes = readBytes(file);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            // Автоприменение схемы/миграций и отчёт валидации (reload/watch)
            ru.pml.api.config.v1.ConfigValidation validation = null;
            if (schema != null) {
                try {
                    validation = schema.apply(this);
                    if (validation != null && !validation.isOk()) {
                        System.out.println("[PML][WARN][Config] " + name + " validation: " + validation.errors());
                    }
                } catch (Throwable t) {
                    System.out.println("[PML][WARN][Config] " + name + " schema apply failed: " + t);
                }
            }
            // Publish validation report as event (log already emitted above)
            if (eventBus != null && validation != null) {
                try {
                    eventBus.post(new ru.pml.api.lifecycle.v1.ConfigEvents.Validation(name, file.toString(), validation.errors()));
                } catch (Throwable ignored) {}
            }
            lastKnownHash = bytes == null ? hashMissing() : hashBytes(bytes);

            java.util.Map<String, String> after = values();
            ConfigReloadEvent afterEvent = new ConfigReloadEvent(name, before, after, false);

            for (Runnable r : reloadListeners) {
                try { r.run(); } catch (Throwable ignored) { }
            }
            for (Consumer<ConfigReloadEvent> l : afterReloadListeners) {
                try { l.accept(afterEvent); } catch (Throwable ignored) { }
            }
            EventBus bus = eventBus;
            if (bus != null) {
                try {
                    bus.post(new ConfigEvents.Reload(name, file.toString(), after, before));
                } catch (Throwable ignored) {
                    // no-op: config reload must not fail because of listeners
                }
            }
        }

        @Override
        public @NotNull AutoCloseable onReload(@NotNull Runnable listener) {
            if (listener == null) throw new IllegalArgumentException("listener must not be null");
            reloadListeners.add(listener);
            return () -> reloadListeners.remove(listener);
        }

        @Override
        public @NotNull AutoCloseable onBeforeReload(@NotNull Consumer<ConfigReloadEvent> listener) {
            if (listener == null) throw new IllegalArgumentException("listener must not be null");
            beforeReloadListeners.add(listener);
            return () -> beforeReloadListeners.remove(listener);
        }

        @Override
        public @NotNull AutoCloseable onAfterReload(@NotNull Consumer<ConfigReloadEvent> listener) {
            if (listener == null) throw new IllegalArgumentException("listener must not be null");
            afterReloadListeners.add(listener);
            return () -> afterReloadListeners.remove(listener);
        }

        @Override
        public synchronized @NotNull java.util.Map<String, String> values() {
            java.util.Map<String, String> out = new java.util.LinkedHashMap<String, String>();
            for (String keyName : props.stringPropertyNames()) {
                out.put(keyName, props.getProperty(keyName));
            }
            return java.util.Collections.unmodifiableMap(out);
        }

        @Override
        public synchronized @NotNull Set<String> keys() {
            return Collections.unmodifiableSet(new LinkedHashSet<String>(props.stringPropertyNames()));
        }

        @Override
        public @NotNull String name() {
            return name;
        }

        @Override
        public @NotNull String path() {
            return file.toString();
        }

        @Override
        public synchronized @NotNull AutoCloseable watch() {
            if (watchTask != null && !watchTask.isCancelled()) {
                final java.util.concurrent.ScheduledFuture<?> existing = watchTask;
                return new AutoCloseable() {
                    @Override public void close() { existing.cancel(false); if (watchTask == existing) watchTask = null; }
                };
            }
            updateWatchFingerprint();
            final java.util.concurrent.ScheduledFuture<?> task = WATCH_EXECUTOR.scheduleAtFixedRate(new Runnable() {
                @Override
                public void run() {
                    try {
                        String current = currentHash();
                        if (current == null) return; // transient read failure
                        String known = lastKnownHash;
                        if (known == null) {
                            lastKnownHash = current;
                            return;
                        }
                        if (!known.equals(current)) {
                            // Debounce partial writes: wait briefly and ensure stable hash.
                            try { Thread.sleep(75L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return; }
                            String stable = currentHash();
                            if (stable == null || !stable.equals(current)) return;
                            reload();
                            // reload() updates lastKnownHash from actual loaded bytes
                        }
                    } catch (Throwable ignored) {
                        // no-op: watcher must not die
                    }
                }
            }, 1L, 1L, java.util.concurrent.TimeUnit.SECONDS);
            watchTask = task;
            return new AutoCloseable() {
                @Override public void close() { task.cancel(false); if (watchTask == task) watchTask = null; }
            };
        }

        @Override
        public boolean isWatching() {
            java.util.concurrent.ScheduledFuture<?> t = watchTask;
            return t != null && !t.isCancelled();
        }

        private synchronized void updateWatchFingerprint() {
            lastKnownHash = currentHash();
        }

        private String currentHash() {
            try {
                if (!Files.exists(file)) return hashMissing();
                return hashBytes(readBytes(file));
            } catch (Throwable ignored) {
                return null; // transient read issue
            }
        }

        private byte[] readBytes(@NotNull Path p) throws IOException {
            InputStream in = Files.newInputStream(p);
            try {
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int r;
                while ((r = in.read(buf)) >= 0) {
                    bos.write(buf, 0, r);
                }
                return bos.toByteArray();
            } finally {
                try { in.close(); } catch (IOException ignored) {}
            }
        }

        private synchronized void loadFromBytes(byte[] bytes) throws IOException {
            Properties p = new Properties();
            java.io.ByteArrayInputStream bin = new java.io.ByteArrayInputStream(bytes == null ? new byte[0] : bytes);
            p.load(bin);
            for (String k : p.stringPropertyNames()) {
                props.setProperty(k, p.getProperty(k));
            }
        }

        private synchronized void loadFromFile() throws IOException {
            if (!Files.exists(file)) return;
            String fmt = ConfigFormats.detectFormat(file);
            if ("properties".equals(fmt)) {
                byte[] bytes = readBytes(file);
                loadFromBytes(bytes);
                return;
            }
            java.util.Map<String, String> m = ConfigFormats.read(file);
            for (java.util.Map.Entry<String, String> e : m.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) props.setProperty(e.getKey(), String.valueOf(e.getValue()));
            }
        }

        void setSchema(ru.pml.api.config.v1.ConfigSchema schema) { this.schema = schema; }

        private String hashMissing() {
            return "<missing>";
        }

        private String hashBytes(byte[] bytes) {
            if (bytes == null) return hashMissing();
            try {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
                byte[] d = md.digest(bytes);
                StringBuilder sb = new StringBuilder(d.length * 2);
                for (int i = 0; i < d.length; i++) {
                    int v = d[i] & 0xff;
                    if (v < 16) sb.append('0');
                    sb.append(Integer.toHexString(v));
                }
                return sb.toString();
            } catch (Exception e) {
                // Fallback: length + java hash
                return bytes.length + ":" + java.util.Arrays.hashCode(bytes);
            }
        }
    }
}
