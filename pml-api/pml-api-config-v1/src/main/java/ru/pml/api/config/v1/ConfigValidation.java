package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Результат валидации конфига.
 */
public final class ConfigValidation {
    private final List<String> errors;

    private ConfigValidation(List<String> errors) {
        this.errors = Collections.unmodifiableList(new ArrayList<String>(errors));
    }

    public static @NotNull ConfigValidation ok() { return new ConfigValidation(Collections.<String>emptyList()); }

    public static @NotNull ConfigValidation of(@NotNull List<String> errors) { return new ConfigValidation(errors); }

    public boolean isOk() { return errors.isEmpty(); }
    public @NotNull List<String> errors() { return errors; }
}
