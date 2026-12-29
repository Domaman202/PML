package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;

/**
 * Событие reload конфига (до/после) с diff.
 */
public final class ConfigReloadEvent {
    private final String name;
    private final Map<String, String> before;
    private final Map<String, String> after;
    private final ConfigDiff diff;
    private final boolean beforeReload;

    public ConfigReloadEvent(@NotNull String name,
                             @NotNull Map<String, String> before,
                             @NotNull Map<String, String> after,
                             boolean beforeReload) {
        this.name = name == null ? "" : name;
        this.before = before == null ? Collections.<String, String>emptyMap() : before;
        this.after = after == null ? Collections.<String, String>emptyMap() : after;
        this.diff = new ConfigDiff(this.before, this.after);
        this.beforeReload = beforeReload;
    }

    public @NotNull String name() { return name; }
    public @NotNull Map<String, String> beforeValues() { return before; }
    public @NotNull Map<String, String> afterValues() { return after; }
    public @NotNull ConfigDiff diff() { return diff; }
    /** {@code true} для события до применения reload (after может быть пустым/предварительным). */
    public boolean isBefore() { return beforeReload; }
    /** {@code true} для события после reload. */
    public boolean isAfter() { return !beforeReload; }
}
