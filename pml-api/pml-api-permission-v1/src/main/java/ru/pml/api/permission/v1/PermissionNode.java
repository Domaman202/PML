package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Metadata for a permission node.
 */
public final class PermissionNode {

    private final String node;
    private final PermissionDefault defaultValue;
    private final String description;

    public PermissionNode(@NotNull String node, @NotNull PermissionDefault defaultValue, @Nullable String description) {
        this.node = Objects.requireNonNull(node, "node").trim();
        this.defaultValue = Objects.requireNonNull(defaultValue, "defaultValue");
        this.description = description == null ? "" : description.trim();
        if (this.node.isEmpty()) throw new IllegalArgumentException("node must not be empty");
    }

    public static @NotNull PermissionNode of(@NotNull String node, @NotNull PermissionDefault defaultValue) {
        return new PermissionNode(node, defaultValue, "");
    }

    public static @NotNull PermissionNode of(@NotNull String node, @NotNull PermissionDefault defaultValue, @Nullable String description) {
        return new PermissionNode(node, defaultValue, description);
    }

    public @NotNull String node() { return node; }
    public @NotNull PermissionDefault defaultValue() { return defaultValue; }
    public @NotNull String description() { return description; }
}
