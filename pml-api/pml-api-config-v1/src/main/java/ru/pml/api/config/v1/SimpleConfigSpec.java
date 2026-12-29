package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/** Простая неизменяемая реализация {@link ConfigSpec} с builder-ом. */
@Stable
public final class SimpleConfigSpec implements ConfigSpec {

    private final Map<String, ConfigEntry> entries;

    private SimpleConfigSpec(Map<String, ConfigEntry> entries) {
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<String, ConfigEntry>(entries));
    }

    /** Создаёт спецификацию из записей. */
    public static @NotNull SimpleConfigSpec of(@NotNull ConfigEntry... entries) {
        Builder b = builder();
        if (entries != null) {
            for (ConfigEntry entry : entries) {
                if (entry != null) {
                    b.entry(entry);
                }
            }
        }
        return b.build();
    }

    public static @NotNull SimpleConfigSpec of(@NotNull Iterable<? extends ConfigEntry> entries) {
        Builder b = builder();
        if (entries != null) {
            for (ConfigEntry entry : entries) {
                if (entry != null) {
                    b.entry(entry);
                }
            }
        }
        return b.build();
    }

    public static @NotNull Builder builder() {
        return new Builder();
    }

    @Override
    public @NotNull Map<String, ConfigEntry> entries() {
        return entries;
    }

    @Override
    public @Nullable ConfigEntry entry(@NotNull String key) {
        if (key == null) return null;
        return entries.get(key);
    }

    /** Builder для {@link SimpleConfigSpec}. */
    public static final class Builder {
        private final Map<String, ConfigEntry> entries = new LinkedHashMap<String, ConfigEntry>();

        public @NotNull Builder entry(@NotNull ConfigEntry entry) {
            if (entry == null || entry.key() == null) {
                throw new IllegalArgumentException("Config entry is required");
            }
            entries.put(entry.key(), entry);
            return this;
        }

        public @NotNull Builder define(@NotNull String key, @NotNull Class<?> type,
                                       @Nullable Object defaultValue, @Nullable String comment) {
            return entry(ConfigEntry.of(key, type, defaultValue, comment));
        }

        public @NotNull Builder defineString(@NotNull String key, @Nullable String defaultValue, @Nullable String comment) {
            return entry(ConfigEntry.ofString(key, defaultValue, comment));
        }

        public @NotNull Builder defineInt(@NotNull String key, int defaultValue, @Nullable String comment) {
            return entry(ConfigEntry.ofInt(key, defaultValue, comment));
        }

        public @NotNull Builder defineLong(@NotNull String key, long defaultValue, @Nullable String comment) {
            return entry(ConfigEntry.ofLong(key, defaultValue, comment));
        }

        public @NotNull Builder defineBool(@NotNull String key, boolean defaultValue, @Nullable String comment) {
            return entry(ConfigEntry.ofBool(key, defaultValue, comment));
        }

        public @NotNull Builder defineDouble(@NotNull String key, double defaultValue, @Nullable String comment) {
            return entry(ConfigEntry.ofDouble(key, defaultValue, comment));
        }

        public @NotNull Builder defineStringList(@NotNull String key, @Nullable List<String> defaultValue, @Nullable String comment) {
            return entry(ConfigEntry.ofStringList(key, defaultValue, comment));
        }

        public @NotNull SimpleConfigSpec build() {
            return new SimpleConfigSpec(entries);
        }
    }
}
