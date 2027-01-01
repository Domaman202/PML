package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.function.Consumer;

/** Простой конфиг без привязки к формату платформы. */
@Stable
@AnyThread
public interface ConfigFactory {

    /**
     * Получает обязательный сервис конфигурации.
     *
     * @param ctx контекст платформы (не {@code null})
     * @return фабрика конфигов (не {@code null})
     */
    static @NotNull ConfigFactory of(@NotNull PlatformContext ctx) {
        return ctx.service(ConfigFactory.class);
    }

    /** Сервиса может не быть на этой платформе. */
    static @NotNull Optional<ConfigFactory> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(ConfigFactory.class);
    }

    /**
     * Открывает/создаёт конфиг по имени.
     *
     * @param name имя конфига (не {@code null})
     * @return конфиг (не {@code null})
     */
    @NotNull
    Config config(@NotNull String name);

    /** Создать конфиг и заполнить отсутствующие ключи дефолтами из спецификации. */
    default @NotNull Config config(@NotNull String name, @Nullable ConfigSpec spec) {
        Config config = config(name);
        if (spec == null) {
            return config;
        }
        if (spec instanceof ConfigSchema) {
            ((ConfigSchema) spec).apply(config);
            return config;
        }
        Map<String, ConfigEntry> entries = spec.entries();
        if (entries == null || entries.isEmpty()) {
            return config;
        }
        for (ConfigEntry entry : entries.values()) {
            if (entry == null || entry.key() == null) {
                continue;
            }
            if (!config.has(entry.key())) {
                config.set(entry.key(), entry.defaultValue());
            }
        }
        return config;
    }

    /** Создать конфиг по схеме (дефолты + миграции + валидация). */
    default @NotNull Config config(@NotNull String name, @Nullable ConfigSchema schema) {
        return config(name, (ConfigSpec) schema);
    }

    /**
     * Возвращает имена известных конфигов (если реализация поддерживает перечисление).
     *
     * @return набор имён конфигов
     */
    default @NotNull Set<String> names() {
        return Collections.emptySet();
    }

    /** Интерфейс конфигурации. */
    interface Config {
        /**
         * @param key ключ (не {@code null})
         * @param fallback значение по умолчанию (может быть {@code null})
         * @return строковое значение или fallback
         */
        @Nullable
        String getString(@NotNull String key, @Nullable String fallback);

        /**
         * @param key ключ (не {@code null})
         * @param fallback значение по умолчанию
         * @return int-значение или fallback
         */
        int getInt(@NotNull String key, int fallback);

        /**
         * @param key ключ (не {@code null})
         * @param fallback значение по умолчанию
         * @return bool-значение или fallback
         */
        boolean getBool(@NotNull String key, boolean fallback);

        /** Дефолтная реализация через {@link #getString}; реализация может переопределить. */
        default long getLong(@NotNull String key, long fallback) {
            String value = getString(key, null);
            if (value == null) {
                return fallback;
            }
            try {
                return Long.parseLong(value.trim());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        /** Дефолтная реализация через {@link #getString}; реализация может переопределить. */
        default double getDouble(@NotNull String key, double fallback) {
            String value = getString(key, null);
            if (value == null) {
                return fallback;
            }
            try {
                return Double.parseDouble(value.trim());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        /**
         * Читает строковый список (разделители: запятая/новая строка/точка с запятой).
         * Пустые элементы отбрасываются, элементы триммятся.
         */
        default @NotNull List<String> getStringList(@NotNull String key, @Nullable List<String> fallback) {
            String value = getString(key, null);
            if (value == null) {
                return fallback == null ? Collections.<String>emptyList()
                        : Collections.unmodifiableList(new ArrayList<String>(fallback));
            }
            String trimmed = value.trim();
            if (trimmed.isEmpty()) {
                return Collections.emptyList();
            }
            String[] parts = trimmed.split("[,;\\n\\r]+");
            List<String> out = new ArrayList<String>(parts.length);
            for (String part : parts) {
                if (part == null) continue;
                String item = part.trim();
                if (!item.isEmpty()) {
                    out.add(item);
                }
            }
            return Collections.unmodifiableList(out);
        }

        /**
         * Устанавливает значение только если ключ отсутствует.
         *
         * @return {@code true}, если значение было установлено
         */
        default boolean setIfAbsent(@NotNull String key, @Nullable Object value) {
            if (has(key)) {
                return false;
            }
            set(key, value);
            return true;
        }

        /**
         * @param key ключ (не {@code null})
         * @return {@code true}, если ключ присутствует
         */
        boolean has(@NotNull String key);

        /**
         * Устанавливает значение (null удаляет ключ).
         *
         * @param key ключ (не {@code null})
         * @param value значение (может быть {@code null})
         */
        void set(@NotNull String key, @Nullable Object value);

        /**
         * Сохраняет конфиг.
         */
        void save();

        /** Перезагружает конфиг с диска (если поддерживается реализацией). */
        default void reload() {
            // optional
        }

        /** Регистрирует хук, вызываемый после успешной перезагрузки конфига. */
        default @NotNull AutoCloseable onReload(@NotNull Runnable listener) {
            return () -> { };
        }

        /** Возвращает копию всех значений (если поддерживается реализацией). */
        default @NotNull Map<String, String> values() {
            return Collections.emptyMap();
        }

        /**
         * Возвращает набор ключей, присутствующих в конфиге.
         *
         * @return набор ключей
         */
        default @NotNull Set<String> keys() {
            return values().keySet();
        }

        /**
         * Возвращает логическое имя конфига.
         *
         * @return имя конфига или пустая строка, если неизвестно
         */
        default @NotNull String name() {
            return "";
        }

        /**
         * Возвращает путь к файлу/источнику конфига в строковом виде (если применимо).
         *
         * @return путь или {@code null}, если источник не файловый/неизвестен
         */
        default @Nullable String path() {
            return null;
        }

        /**
         * Запускает наблюдение за источником конфига и авто-reload при изменениях.
         * Реализация по умолчанию ничего не делает.
         *
         * @return handle для остановки наблюдения
         */
        default @NotNull AutoCloseable watch() {
            return new AutoCloseable() {
                @Override
                public void close() {
                    // no-op
                }
            };
        }

        /** @return {@code true}, если наблюдение активно */
        default boolean isWatching() {
            return false;
        }

        // ---- Typed lists / objects (Config API v2) ----

        default @NotNull List<Integer> getIntList(@NotNull String key, @Nullable List<Integer> fallback) {
            List<String> raw = getStringList(key, null);
            if (raw.isEmpty() && getString(key, null) == null) {
                return fallback == null ? Collections.<Integer>emptyList() : Collections.unmodifiableList(new ArrayList<Integer>(fallback));
            }
            List<Integer> out = new ArrayList<Integer>();
            for (String v : raw) { try { out.add(Integer.parseInt(v.trim())); } catch (NumberFormatException ignored) {} }
            return Collections.unmodifiableList(out);
        }

        default @NotNull List<Long> getLongList(@NotNull String key, @Nullable List<Long> fallback) {
            List<String> raw = getStringList(key, null);
            if (raw.isEmpty() && getString(key, null) == null) {
                return fallback == null ? Collections.<Long>emptyList() : Collections.unmodifiableList(new ArrayList<Long>(fallback));
            }
            List<Long> out = new ArrayList<Long>();
            for (String v : raw) { try { out.add(Long.parseLong(v.trim())); } catch (NumberFormatException ignored) {} }
            return Collections.unmodifiableList(out);
        }

        default @NotNull List<Boolean> getBoolList(@NotNull String key, @Nullable List<Boolean> fallback) {
            List<String> raw = getStringList(key, null);
            if (raw.isEmpty() && getString(key, null) == null) {
                return fallback == null ? Collections.<Boolean>emptyList() : Collections.unmodifiableList(new ArrayList<Boolean>(fallback));
            }
            List<Boolean> out = new ArrayList<Boolean>();
            for (String v : raw) {
                String t = v == null ? "" : v.trim().toLowerCase();
                if ("true".equals(t) || "1".equals(t) || "yes".equals(t) || "on".equals(t)) out.add(Boolean.TRUE);
                else if ("false".equals(t) || "0".equals(t) || "no".equals(t) || "off".equals(t)) out.add(Boolean.FALSE);
            }
            return Collections.unmodifiableList(out);
        }

        /**
         * Возвращает "секцию/объект" как map ключ->значение по префиксу (dotted keys).
         * Пример: prefix "db" вернёт "host" для ключа "db.host".
         */
        default @NotNull Map<String, String> section(@NotNull String prefix) {
            String p = prefix == null ? "" : prefix.trim();
            if (p.isEmpty()) return values();
            String dot = p.endsWith(".") ? p : (p + ".");
            Map<String, String> out = new LinkedHashMap<String, String>();
            for (Map.Entry<String, String> e : values().entrySet()) {
                String k = e.getKey();
                if (k != null && k.startsWith(dot)) out.put(k.substring(dot.length()), e.getValue());
            }
            return Collections.unmodifiableMap(out);
        }

        /** Записывает "секцию/объект" (dotted keys). */
        default void setSection(@NotNull String prefix, @Nullable Map<String, ?> values) {
            String p = prefix == null ? "" : prefix.trim();
            String dot = p.isEmpty() ? "" : (p.endsWith(".") ? p : (p + "."));
            if (values == null) return;
            for (Map.Entry<String, ?> e : values.entrySet()) {
                if (e.getKey() == null) continue;
                set(dot + e.getKey(), e.getValue());
            }
        }

        /** Снимок значений для diff. */
        default @NotNull Map<String, String> snapshot() { return values(); }

        /** Хук до reload (получает событие; after может быть пустым). */
        default @NotNull AutoCloseable onBeforeReload(@NotNull Consumer<ConfigReloadEvent> listener) { return () -> { }; }

        /** Хук после reload (с diff before/after). */
        default @NotNull AutoCloseable onAfterReload(@NotNull Consumer<ConfigReloadEvent> listener) { return () -> { }; }
    }
}
