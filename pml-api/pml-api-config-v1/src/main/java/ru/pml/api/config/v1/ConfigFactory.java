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
        default @NotNull java.util.Map<String, String> values() {
            return java.util.Collections.emptyMap();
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
    }
}
