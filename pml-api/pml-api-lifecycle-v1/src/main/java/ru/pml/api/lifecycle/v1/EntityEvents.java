package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.UUID;

/**
 * События сущностей (кроссплатформенный минимум).
 */
@Stable
public final class EntityEvents {
    private EntityEvents() {}

    /** Сущность заспавнилась (best-effort). */
    public static final class Spawn extends CancellableEvent {
        private final PlatformContext context;
        private final UUID entityId;
        private final Identifier entityType;
        private final Identifier worldId;
        private final Object nativeEntity;

        public Spawn(@NotNull PlatformContext context, @Nullable UUID entityId, @NotNull Identifier entityType,
                     @Nullable Identifier worldId, @Nullable Object nativeEntity) {
            this.context = context;
            this.entityId = entityId;
            this.entityType = entityType;
            this.worldId = worldId;
            this.nativeEntity = nativeEntity;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable UUID entityId() { return entityId; }
        public @NotNull Identifier entityType() { return entityType; }
        public @Nullable Identifier worldId() { return worldId; }
        public @Nullable Object nativeEntity() { return nativeEntity; }
    }

    /** Сущность удалена/деспавнена (best-effort). */
    public static final class Remove extends Event {
        private final PlatformContext context;
        private final UUID entityId;
        private final Identifier entityType;
        private final Identifier worldId;
        private final Object nativeEntity;

        public Remove(@NotNull PlatformContext context, @Nullable UUID entityId, @NotNull Identifier entityType,
                      @Nullable Identifier worldId, @Nullable Object nativeEntity) {
            this.context = context;
            this.entityId = entityId;
            this.entityType = entityType;
            this.worldId = worldId;
            this.nativeEntity = nativeEntity;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable UUID entityId() { return entityId; }
        public @NotNull Identifier entityType() { return entityType; }
        public @Nullable Identifier worldId() { return worldId; }
        public @Nullable Object nativeEntity() { return nativeEntity; }
    }
}
