package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

/** Простая неизменяемая реализация {@link ConfigEntry}. */
@Stable
public final class SimpleConfigEntry implements ConfigEntry {

    private final String key;
    private final Class<?> type;
    private final Object defaultValue;
    private final String comment;

    public SimpleConfigEntry(@NotNull String key, @NotNull Class<?> type,
                             @Nullable Object defaultValue, @Nullable String comment) {
        if (key == null || key.trim().isEmpty()) {
            throw new IllegalArgumentException("Config key is required");
        }
        if (type == null) {
            throw new IllegalArgumentException("Config entry type is required: " + key);
        }
        this.key = key;
        this.type = type;
        this.defaultValue = defaultValue;
        this.comment = comment == null ? "" : comment;
    }

    /** Удобная фабрика (то же, что {@link ConfigEntry#of}). */
    public static @NotNull SimpleConfigEntry of(@NotNull String key, @NotNull Class<?> type,
                                                @Nullable Object defaultValue, @Nullable String comment) {
        return new SimpleConfigEntry(key, type, defaultValue, comment);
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

    @Override
    public String toString() {
        return "ConfigEntry{" + key + ":" + type.getSimpleName() + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ConfigEntry)) return false;
        ConfigEntry that = (ConfigEntry) o;
        if (!key.equals(that.key())) return false;
        if (!type.equals(that.type())) return false;
        if (defaultValue != null ? !defaultValue.equals(that.defaultValue()) : that.defaultValue() != null) return false;
        return comment.equals(that.comment());
    }

    @Override
    public int hashCode() {
        int result = key.hashCode();
        result = 31 * result + type.hashCode();
        result = 31 * result + (defaultValue != null ? defaultValue.hashCode() : 0);
        result = 31 * result + comment.hashCode();
        return result;
    }
}
