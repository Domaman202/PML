package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Простой биндинг section -> объект (POJO/record-like) поверх Config API.
 */
public final class ConfigBinder {
    private ConfigBinder() {}

    /** Маппит section (dotted keys) в объект. */
    public static <T> @NotNull T bind(@NotNull ConfigFactory.Config config, @NotNull String prefix, @NotNull Function<Map<String, String>, T> mapper) {
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(mapper, "mapper");
        return mapper.apply(new LinkedHashMap<String, String>(config.section(prefix)));
    }

    /** Пишет объект (как map полей) в section. */
    public static void write(@NotNull ConfigFactory.Config config, @NotNull String prefix, @NotNull Map<String, ?> values) {
        config.setSection(prefix, values);
    }
}
