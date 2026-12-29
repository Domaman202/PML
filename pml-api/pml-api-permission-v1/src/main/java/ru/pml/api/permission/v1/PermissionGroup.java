package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Группа прав с наследованием.
 */
public final class PermissionGroup {
    private final String name;
    private final Set<String> parents;
    private final Map<String, Boolean> permissions;

    private PermissionGroup(Builder b) {
        this.name = b.name;
        this.parents = Collections.unmodifiableSet(new LinkedHashSet<String>(b.parents));
        this.permissions = Collections.unmodifiableMap(new LinkedHashMap<String, Boolean>(b.permissions));
    }

    public static @NotNull Builder builder(@NotNull String name) { return new Builder(name); }

    public @NotNull String name() { return name; }
    /** Родительские группы (наследование). */
    public @NotNull Set<String> parents() { return parents; }
    /** Явные ноды группы: node -> allow/deny. */
    public @NotNull Map<String, Boolean> permissions() { return permissions; }

    public static final class Builder {
        private final String name;
        private final Set<String> parents = new LinkedHashSet<String>();
        private final Map<String, Boolean> permissions = new LinkedHashMap<String, Boolean>();

        private Builder(String name) {
            this.name = Objects.requireNonNull(name, "name").trim();
            if (this.name.isEmpty()) throw new IllegalArgumentException("name must not be empty");
        }

        public @NotNull Builder parent(@NotNull String parent) {
            if (parent != null && !parent.trim().isEmpty()) parents.add(parent.trim());
            return this;
        }

        public @NotNull Builder allow(@NotNull String node) { permissions.put(node, Boolean.TRUE); return this; }
        public @NotNull Builder deny(@NotNull String node) { permissions.put(node, Boolean.FALSE); return this; }

        public @NotNull PermissionGroup build() { return new PermissionGroup(this); }
    }
}
