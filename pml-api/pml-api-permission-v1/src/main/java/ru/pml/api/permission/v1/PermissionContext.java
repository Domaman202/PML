package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Collection;

/**
 * Контекст проверки прав (player/world/groups/атрибуты).
 */
public final class PermissionContext {
    private final Object subject;
    private final UUID playerId;
    private final String playerName;
    private final String world;
    private final Set<String> groups;
    private final Map<String, String> attributes;

    private PermissionContext(Builder b) {
        this.subject = b.subject;
        this.playerId = b.playerId;
        this.playerName = b.playerName == null ? "" : b.playerName;
        this.world = b.world == null ? "" : b.world;
        this.groups = Collections.unmodifiableSet(new LinkedHashSet<String>(b.groups));
        this.attributes = Collections.unmodifiableMap(new LinkedHashMap<String, String>(b.attributes));
    }

    public static @NotNull Builder builder(@NotNull Object subject) { return new Builder(subject); }

    public static @NotNull PermissionContext of(@NotNull Object subject) { return builder(subject).build(); }

    public @NotNull Object subject() { return subject; }
    public @Nullable UUID playerId() { return playerId; }
    public @NotNull String playerName() { return playerName; }
    public @NotNull String world() { return world; }
    public @NotNull Set<String> groups() { return groups; }
    public @NotNull Map<String, String> attributes() { return attributes; }

    public @Nullable String attribute(@NotNull String key) { return attributes.get(key); }

    public static final class Builder {
        private final Object subject;
        private UUID playerId;
        private String playerName;
        private String world;
        private final Set<String> groups = new LinkedHashSet<String>();
        private final Map<String, String> attributes = new LinkedHashMap<String, String>();

        private Builder(Object subject) { this.subject = Objects.requireNonNull(subject, "subject"); }

        public @NotNull Builder playerId(@Nullable UUID playerId) { this.playerId = playerId; return this; }
        public @NotNull Builder playerName(@Nullable String playerName) { this.playerName = playerName; return this; }
        public @NotNull Builder world(@Nullable String world) { this.world = world; return this; }
        public @NotNull Builder group(@Nullable String group) {
            if (group != null && !group.trim().isEmpty()) this.groups.add(group.trim());
            return this;
        }
        public @NotNull Builder groups(@Nullable Collection<String> groups) {
            if (groups != null) for (String g : groups) group(g);
            return this;
        }
        public @NotNull Builder attribute(@NotNull String key, @Nullable String value) {
            if (key != null && !key.trim().isEmpty() && value != null) this.attributes.put(key.trim(), value);
            return this;
        }
        public @NotNull PermissionContext build() { return new PermissionContext(this); }
    }
}
