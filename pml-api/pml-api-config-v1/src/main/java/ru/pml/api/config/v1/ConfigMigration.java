package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;

/**
 * Миграция конфига между версиями схемы.
 */
@FunctionalInterface
public interface ConfigMigration {
    /**
     * Применяет миграцию к конфигу.
     * @param config конфиг
     */
    void migrate(@NotNull ConfigFactory.Config config);

    /** Версия, с которой мигрируем. */
    default int fromVersion() { return -1; }
    /** Версия, на которую мигрируем. */
    default int toVersion() { return -1; }
}
