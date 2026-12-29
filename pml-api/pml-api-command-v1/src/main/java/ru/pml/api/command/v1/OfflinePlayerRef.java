package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.UUID;

/** Ссылка на игрока по имени или UUID (может быть оффлайн). */
public final class OfflinePlayerRef {
    private final String name;
    private final UUID uuid;
    public OfflinePlayerRef(@Nullable String name, @Nullable UUID uuid) { this.name = name; this.uuid = uuid; }
    public @Nullable String name() { return name; }
    public @Nullable UUID uuid() { return uuid; }
    public boolean hasUuid() { return uuid != null; }
    public @NotNull String display() { return uuid != null ? (name != null ? name + " (" + uuid + ")" : uuid.toString()) : (name == null ? "?" : name); }
    @Override public String toString() { return display(); }
}
