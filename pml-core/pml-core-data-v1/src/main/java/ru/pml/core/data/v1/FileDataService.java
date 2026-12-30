package ru.pml.core.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.data.v1.DataService;
import ru.pml.api.data.v1.PersistentDataContainer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * File-backed реализация {@link DataService}.
 *
 * <p>Хранит каждый контейнер в отдельном JSON-файле. Загрузка выполняется лениво при первом обращении,
 * сохранение — только для dirty-контейнеров через {@link #flush()}.</p>
 */
public final class FileDataService implements DataService {
    private final Path root;
    private final Map<String, Entry> entries = new ConcurrentHashMap<String, Entry>();

    /**
     * @param root корневая директория хранилища
     */
    public FileDataService(@NotNull Path root) {
        this.root = Objects.requireNonNull(root, "root");
    }

    /** @return корневая директория хранилища. */
    public @NotNull Path root() {
        return root;
    }

    @Override
    public @NotNull PersistentDataContainer global() {
        return container("global", root.resolve("global.json"));
    }

    @Override
    public @NotNull PersistentDataContainer world(@NotNull Identifier worldId) {
        if (worldId == null) throw new IllegalArgumentException("worldId must not be null");
        String name = sanitize(worldId.toString());
        return container("world:" + worldId, root.resolve("worlds").resolve(name + ".json"));
    }

    @Override
    public @NotNull PersistentDataContainer player(@NotNull UUID playerId) {
        if (playerId == null) throw new IllegalArgumentException("playerId must not be null");
        return container("player:" + playerId, root.resolve("players").resolve(playerId.toString() + ".json"));
    }

    @Override
    public @NotNull PersistentDataContainer custom(@NotNull Identifier scope, @NotNull String key) {
        if (scope == null) throw new IllegalArgumentException("scope must not be null");
        if (key == null || key.trim().isEmpty()) throw new IllegalArgumentException("key must not be empty");
        String s = sanitize(scope.toString());
        String k = sanitize(key);
        return container("custom:" + scope + ":" + key, root.resolve("custom").resolve(s).resolve(k + ".json"));
    }

    private PersistentDataContainer container(String id, Path file) {
        Entry existing = entries.get(id);
        if (existing != null) return existing.container;
        synchronized (entries) {
            Entry again = entries.get(id);
            if (again != null) return again.container;
            MapDataContainer c = new MapDataContainer();
            load(file, c);
            Entry created = new Entry(file, c);
            entries.put(id, created);
            return c;
        }
    }

    private static void load(Path file, MapDataContainer c) {
        try {
            if (!Files.exists(file)) return;
            byte[] bytes = Files.readAllBytes(file);
            if (bytes.length == 0) return;
            String json = new String(bytes, StandardCharsets.UTF_8);
            if (json.trim().isEmpty()) return;
            c.loadJson(json);
        } catch (Throwable t) {
            // Не падаем при повреждённом/недоступном файле: оставляем пустой контейнер.
            System.err.println("[PML][Data] Failed to load data container from " + file + ": " + t);
        }
    }

    @Override
    public void flush() throws IOException {
        IOException first = null;
        for (Entry e : entries.values()) {
            MapDataContainer c = e.container;
            Path file = e.file;
            if (!c.isDirty()) continue;
            synchronized (c) {
                if (!c.isDirty()) continue;
                try {
                    writeAtomically(file, c.toJsonString());
                    c.markClean();
                } catch (IOException ex) {
                    if (first == null) first = ex;
                } catch (RuntimeException ex) {
                    if (first == null) first = new IOException("Failed to save data container: " + file, ex);
                }
            }
        }
        if (first != null) throw first;
    }

    private static void writeAtomically(Path file, String json) throws IOException {
        Path parent = file.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Files.write(tmp, bytes);
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String sanitize(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '.' || c == '-' || c == '_';
            sb.append(ok ? c : '_');
        }
        String out = sb.toString();
        return out.isEmpty() ? "_" : out;
    }

    private static final class Entry {
        final Path file;
        final MapDataContainer container;

        Entry(Path file, MapDataContainer container) {
            this.file = file;
            this.container = container;
        }
    }
}
