package ru.pml.loader.agent;

import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Minimal global property service for Fabric Mixin in standalone/agent mode.
 */
public final class StandaloneGlobalPropertyService implements IGlobalPropertyService {

    private final Map<String, Key> keys = new ConcurrentHashMap<String, Key>();
    private final Map<IPropertyKey, Object> values = new ConcurrentHashMap<IPropertyKey, Object>();

    @Override
    public IPropertyKey resolveKey(String name) {
        if (name == null) throw new IllegalArgumentException("name is null");
        Key existing = keys.get(name);
        if (existing != null) return existing;
        Key created = new Key(name);
        Key prev = keys.putIfAbsent(name, created);
        return prev != null ? prev : created;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(IPropertyKey key) {
        return (T) values.get(key);
    }

    @Override
    public void setProperty(IPropertyKey key, Object value) {
        if (key == null) return;
        if (value == null) {
            values.remove(key);
        } else {
            values.put(key, value);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(IPropertyKey key, T defaultValue) {
        Object v = values.get(key);
        return v != null ? (T) v : defaultValue;
    }

    @Override
    public String getPropertyString(IPropertyKey key, String defaultValue) {
        Object v = values.get(key);
        return v != null ? String.valueOf(v) : defaultValue;
    }

    private static final class Key implements IPropertyKey {
        private final String name;

        Key(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }

        @Override
        public int hashCode() {
            return name.hashCode();
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof Key && ((Key) obj).name.equals(this.name);
        }
    }
}
