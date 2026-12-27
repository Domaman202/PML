package ru.pml.core.config.v1;

import ru.pml.api.config.v1.ConfigEntry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.config.v1.ConfigSpec;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Сборка {@link ConfigSpec} с типизированными объявлениями ключей. */
public final class ConfigSpecBuilder {

    private final Map<String, ConfigEntry> entries = new LinkedHashMap<String, ConfigEntry>();

    private ConfigSpecBuilder() {
    }

    /** @return новый builder */
    public static @NotNull ConfigSpecBuilder create() {
        return new ConfigSpecBuilder();
    }

    /** @param key ключ @param defaultValue значение по умолчанию @param comment комментарий @return этот builder */
    public @NotNull ConfigSpecBuilder defineString(@NotNull String key, @Nullable String defaultValue, @Nullable String comment) {
        return define(key, String.class, defaultValue, comment);
    }

    /** @param key ключ @param defaultValue значение по умолчанию @param comment комментарий @return этот builder */
    public @NotNull ConfigSpecBuilder defineInt(@NotNull String key, int defaultValue, @Nullable String comment) {
        return define(key, Integer.class, Integer.valueOf(defaultValue), comment);
    }

    /** @param key ключ @param defaultValue значение по умолчанию @param comment комментарий @return этот builder */
    public @NotNull ConfigSpecBuilder defineLong(@NotNull String key, long defaultValue, @Nullable String comment) {
        return define(key, Long.class, Long.valueOf(defaultValue), comment);
    }

    /** @param key ключ @param defaultValue значение по умолчанию @param comment комментарий @return этот builder */
    public @NotNull ConfigSpecBuilder defineBool(@NotNull String key, boolean defaultValue, @Nullable String comment) {
        return define(key, Boolean.class, Boolean.valueOf(defaultValue), comment);
    }

    /** @param key ключ @param defaultValue значение по умолчанию @param comment комментарий @return этот builder */
    public @NotNull ConfigSpecBuilder defineDouble(@NotNull String key, double defaultValue, @Nullable String comment) {
        return define(key, Double.class, Double.valueOf(defaultValue), comment);
    }

    private ConfigSpecBuilder define(String key, Class<?> type, Object defaultValue, String comment) {
        if (key == null || key.trim().isEmpty()) {
            throw new IllegalArgumentException("Config key is required");
        }
        if (type == null) {
            throw new IllegalArgumentException("Config entry type is required: " + key);
        }
        entries.put(key, new SimpleEntry(key, type, defaultValue, comment == null ? "" : comment));
        return this;
    }

    /** @return собранная спецификация */
    public @NotNull ConfigSpec build() {
        return new SimpleSpec(entries);
    }

    private static final class SimpleEntry implements ConfigEntry {
        private final String key;
        private final Class<?> type;
        private final Object defaultValue;
        private final String comment;

        private SimpleEntry(String key, Class<?> type, Object defaultValue, String comment) {
            this.key = key;
            this.type = type;
            this.defaultValue = defaultValue;
            this.comment = comment;
        }

        @Override
        public @NotNull String key() {
            return key;
        }

        @Override
        public @NotNull Class<?> type() {
            return type;
        }

        @Override
        public @Nullable Object defaultValue() {
            return defaultValue;
        }

        @Override
        public @NotNull String comment() {
            return comment;
        }
    }

    private static final class SimpleSpec implements ConfigSpec {
        private final Map<String, ConfigEntry> entries;

        private SimpleSpec(Map<String, ConfigEntry> source) {
            this.entries = Collections.unmodifiableMap(
                    new LinkedHashMap<String, ConfigEntry>(source));
        }

        @Override
        public @NotNull Map<String, ConfigEntry> entries() {
            return entries;
        }

        @Override
        public @Nullable ConfigEntry entry(@NotNull String key) {
            return entries.get(key);
        }
    }
}
