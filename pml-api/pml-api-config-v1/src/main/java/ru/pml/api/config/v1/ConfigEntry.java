package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

/** Одно объявление ключа: тип, значение по умолчанию и комментарий. */
@Stable
public interface ConfigEntry {

    /** @return ключ (не {@code null}) */
    @NotNull
    String key();

    /** @return тип значения (не {@code null}) */
    @NotNull
    Class<?> type();

    /** @return значение по умолчанию (может быть {@code null}) */
    @Nullable
    Object defaultValue();

    /** @return комментарий (не {@code null}, может быть пустым) */
    @NotNull
    String comment();

    /** Создаёт простую запись спецификации. */
    static @NotNull ConfigEntry of(@NotNull String key, @NotNull Class<?> type,
                                   @Nullable Object defaultValue, @Nullable String comment) {
        return new SimpleConfigEntry(key, type, defaultValue, comment);
    }

    static @NotNull ConfigEntry ofString(@NotNull String key, @Nullable String defaultValue, @Nullable String comment) {
        return of(key, String.class, defaultValue, comment);
    }

    static @NotNull ConfigEntry ofInt(@NotNull String key, int defaultValue, @Nullable String comment) {
        return of(key, Integer.class, Integer.valueOf(defaultValue), comment);
    }

    static @NotNull ConfigEntry ofLong(@NotNull String key, long defaultValue, @Nullable String comment) {
        return of(key, Long.class, Long.valueOf(defaultValue), comment);
    }

    static @NotNull ConfigEntry ofBool(@NotNull String key, boolean defaultValue, @Nullable String comment) {
        return of(key, Boolean.class, Boolean.valueOf(defaultValue), comment);
    }

    static @NotNull ConfigEntry ofDouble(@NotNull String key, double defaultValue, @Nullable String comment) {
        return of(key, Double.class, Double.valueOf(defaultValue), comment);
    }
}
