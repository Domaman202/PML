package ru.pml.core.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.data.v1.DataElement;
import ru.pml.api.data.v1.DataKey;
import ru.pml.api.data.v1.PersistentDataContainer;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Простая in-memory реализация {@link PersistentDataContainer} на базе map.
 *
 * <p>Потокобезопасность: все операции синхронизированы на экземпляре контейнера.</p>
 */
final class MapDataContainer implements PersistentDataContainer {
    private final Map<String, DataElement> map = new LinkedHashMap<String, DataElement>();
    private boolean dirty = false;

    @Override
    public synchronized <T> @NotNull Optional<T> get(@NotNull DataKey<T> key) {
        if (key == null) throw new IllegalArgumentException("key must not be null");
        DataElement el = map.get(key.id().toString());
        if (el == null || el.isNull()) return Optional.empty();
        try {
            return Optional.of(key.codec().decode(el));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to decode data key " + key.id(), e);
        }
    }

    @Override
    public synchronized <T> void set(@NotNull DataKey<T> key, @NotNull T value) {
        if (key == null) throw new IllegalArgumentException("key must not be null");
        if (value == null) throw new IllegalArgumentException("value must not be null");
        try {
            DataElement el = key.codec().encode(value);
            map.put(key.id().toString(), el == null ? DataElement.ofNull() : el);
            dirty = true;
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to encode data key " + key.id(), e);
        }
    }

    @Override
    public synchronized boolean has(@NotNull Identifier keyId) {
        return keyId != null && map.containsKey(keyId.toString());
    }

    @Override
    public synchronized void remove(@NotNull Identifier keyId) {
        if (keyId == null) return;
        if (map.remove(keyId.toString()) != null) dirty = true;
    }

    @Override
    public synchronized @NotNull Set<Identifier> keys() {
        LinkedHashSet<Identifier> out = new LinkedHashSet<Identifier>();
        for (String k : map.keySet()) {
            try {
                out.add(Identifier.of(k));
            } catch (Throwable ignored) {
                // пропускаем повреждённый ключ, чтобы не ломать чтение контейнера
            }
        }
        return out;
    }

    @Override
    public synchronized @NotNull DataElement snapshot() {
        return DataElement.ofMap(new LinkedHashMap<String, DataElement>(map));
    }

    @Override
    public synchronized void load(@NotNull DataElement snapshot) {
        map.clear();
        if (snapshot != null && snapshot.type() == ru.pml.api.data.v1.DataType.MAP) {
            map.putAll(snapshot.asMap());
        }
        dirty = false;
    }

    synchronized boolean isDirty() { return dirty; }

    synchronized void markClean() { dirty = false; }

    synchronized String toJsonString() { return DataElementJson.toJsonString(snapshot()); }

    synchronized void loadJson(String json) { load(DataElementJson.fromJsonString(json)); }
}
