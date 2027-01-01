package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Consumer;

/**
 * Схема конфига: версия, ключи/дефолты, миграции, валидация.
 */
public final class ConfigSchema implements ConfigSpec {
    private final int version;
    private final Map<String, ConfigEntry> entries;
    private final List<ConfigMigration> migrations;
    private final Function<ConfigFactory.Config, ConfigValidation> validator;
    private final String versionKey;

    private ConfigSchema(Builder b) {
        this.version = b.version;
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<String, ConfigEntry>(b.entries));
        this.migrations = Collections.unmodifiableList(new ArrayList<ConfigMigration>(b.migrations));
        this.validator = b.validator;
        this.versionKey = b.versionKey;
    }

    public static @NotNull Builder builder() { return new Builder(); }

    public int version() { return version; }
    public @NotNull String versionKey() { return versionKey; }
    public @NotNull List<ConfigMigration> migrations() { return migrations; }

    @Override
    public @NotNull Map<String, ConfigEntry> entries() { return entries; }

    @Override
    public @Nullable ConfigEntry entry(@NotNull String key) { return entries.get(key); }

    /** Валидирует конфиг. */
    public @NotNull ConfigValidation validate(@NotNull ConfigFactory.Config config) {
        List<String> errors = new ArrayList<String>();
        for (ConfigEntry e : entries.values()) {
            if (e == null) continue;
            String key = e.key();
            if (!config.has(key)) continue;
            Object def = e.defaultValue();
            String raw = config.getString(key, null);
            if (raw == null) continue;
            if (def instanceof Integer) {
                try { Integer.parseInt(raw.trim()); } catch (NumberFormatException ex) { errors.add(key + ": ожидается int"); }
            } else if (def instanceof Long) {
                try { Long.parseLong(raw.trim()); } catch (NumberFormatException ex) { errors.add(key + ": ожидается long"); }
            } else if (def instanceof Boolean) {
                String v = raw.trim().toLowerCase();
                if (!("true".equals(v)||"false".equals(v)||"1".equals(v)||"0".equals(v)||"yes".equals(v)||"no".equals(v)))
                    errors.add(key + ": ожидается boolean");
            } else if (def instanceof Double || def instanceof Float) {
                try { Double.parseDouble(raw.trim()); } catch (NumberFormatException ex) { errors.add(key + ": ожидается number"); }
            }
        }
        if (validator != null) {
            ConfigValidation custom = validator.apply(config);
            if (custom != null && !custom.isOk()) errors.addAll(custom.errors());
        }
        return ConfigValidation.of(errors);
    }

    /** Применяет дефолты, миграции версий и возвращает результат валидации. */
    public @NotNull ConfigValidation apply(@NotNull ConfigFactory.Config config) {
        Objects.requireNonNull(config, "config");
        // defaults
        for (ConfigEntry entry : entries.values()) {
            if (entry == null || entry.key() == null) continue;
            config.setIfAbsent(entry.key(), entry.defaultValue());
        }
        // migrations
        int current = config.getInt(versionKey, 0);
        if (version > 0 && current < version) {
            for (ConfigMigration m : migrations) {
                if (m == null) continue;
                int from = m.fromVersion();
                int to = m.toVersion();
                if ((from < 0 || current == from) && (to < 0 || to > current) && to <= version) {
                    m.migrate(config);
                    if (to > 0) current = to;
                }
            }
            config.set(versionKey, version);
        } else if (version > 0 && !config.has(versionKey)) {
            config.set(versionKey, version);
        }
        return validate(config);
    }

    public static final class Builder {
        private int version = 1;
        private String versionKey = "config_version";
        private final Map<String, ConfigEntry> entries = new LinkedHashMap<String, ConfigEntry>();
        private final List<ConfigMigration> migrations = new ArrayList<ConfigMigration>();
        private Function<ConfigFactory.Config, ConfigValidation> validator;

        public @NotNull Builder version(int version) { this.version = version; return this; }
        public @NotNull Builder versionKey(@NotNull String key) { this.versionKey = Objects.requireNonNull(key, "key"); return this; }
        public @NotNull Builder entry(@NotNull String key, @Nullable Object defaultValue) {
            Class<?> type = defaultValue == null ? String.class : defaultValue.getClass();
            entries.put(key, new SimpleConfigEntry(key, type, defaultValue, ""));
            return this;
        }
        public @NotNull Builder entry(@NotNull ConfigEntry entry) { entries.put(entry.key(), entry); return this; }
        public @NotNull Builder migration(@NotNull ConfigMigration migration) { migrations.add(Objects.requireNonNull(migration, "migration")); return this; }
        public @NotNull Builder migration(final int from, final int to, @NotNull final Consumer<ConfigFactory.Config> fn) {
            migrations.add(new ConfigMigration() {
                @Override public void migrate(@NotNull ConfigFactory.Config config) { fn.accept(config); }
                @Override public int fromVersion() { return from; }
                @Override public int toVersion() { return to; }
            });
            return this;
        }
        public @NotNull Builder validator(@Nullable Function<ConfigFactory.Config, ConfigValidation> validator) { this.validator = validator; return this; }
        public @NotNull ConfigSchema build() { return new ConfigSchema(this); }
    }
}
