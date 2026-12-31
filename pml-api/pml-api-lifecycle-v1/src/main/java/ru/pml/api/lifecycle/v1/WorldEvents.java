package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.UUID;

/**
 * События мира/блоков (кроссплатформенный минимум).
 */
@Stable
public final class WorldEvents {
    private WorldEvents() {}

    /** Блок изменён/сломано игроком (best-effort, может быть не на всех платформах). */
    public static final class BlockBreak extends CancellableEvent {
        private final PlatformContext context;
        private final Identifier worldId;
        private final int x;
        private final int y;
        private final int z;
        private final Identifier blockId;
        private final UUID playerId;
        private final Object nativePlayer;

        public BlockBreak(@NotNull PlatformContext context, @NotNull Identifier worldId, int x, int y, int z,
                          @NotNull Identifier blockId, @Nullable UUID playerId, @Nullable Object nativePlayer) {
            this.context = context;
            this.worldId = worldId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId;
            this.playerId = playerId;
            this.nativePlayer = nativePlayer;
        }

        public @NotNull PlatformContext context() { return context; }
        public @NotNull Identifier worldId() { return worldId; }
        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }
        public @NotNull Identifier blockId() { return blockId; }
        public @Nullable UUID playerId() { return playerId; }
        public @Nullable Object nativePlayer() { return nativePlayer; }
    }

    /** Блок размещён игроком (best-effort). */
    public static final class BlockPlace extends CancellableEvent {
        private final PlatformContext context;
        private final Identifier worldId;
        private final int x;
        private final int y;
        private final int z;
        private final Identifier blockId;
        private final UUID playerId;
        private final Object nativePlayer;

        public BlockPlace(@NotNull PlatformContext context, @NotNull Identifier worldId, int x, int y, int z,
                          @NotNull Identifier blockId, @Nullable UUID playerId, @Nullable Object nativePlayer) {
            this.context = context;
            this.worldId = worldId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId;
            this.playerId = playerId;
            this.nativePlayer = nativePlayer;
        }

        public @NotNull PlatformContext context() { return context; }
        public @NotNull Identifier worldId() { return worldId; }
        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }
        public @NotNull Identifier blockId() { return blockId; }
        public @Nullable UUID playerId() { return playerId; }
        public @Nullable Object nativePlayer() { return nativePlayer; }
    }
}
