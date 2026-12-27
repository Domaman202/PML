package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.UUID;

/** События игроков (кроссплатформенный минимум). */
@Stable
public final class PlayerEvents {
    private PlayerEvents() {}

    /** Игрок присоединился к серверу. */
    public static final class Join extends Event {
        private final PlatformContext context;
        private final UUID playerId;
        private final String playerName;
        private final Object nativePlayer;

        public Join(@NotNull PlatformContext context, @Nullable UUID playerId, @NotNull String playerName, @Nullable Object nativePlayer) {
            this.context = context;
            this.playerId = playerId;
            this.playerName = playerName == null ? "unknown" : playerName;
            this.nativePlayer = nativePlayer;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable UUID playerId() { return playerId; }
        public @NotNull String playerName() { return playerName; }
        public @Nullable Object nativePlayer() { return nativePlayer; }
    }

    /** Игрок покинул сервер. */
    public static final class Quit extends Event {
        private final PlatformContext context;
        private final UUID playerId;
        private final String playerName;
        private final Object nativePlayer;

        public Quit(@NotNull PlatformContext context, @Nullable UUID playerId, @NotNull String playerName, @Nullable Object nativePlayer) {
            this.context = context;
            this.playerId = playerId;
            this.playerName = playerName == null ? "unknown" : playerName;
            this.nativePlayer = nativePlayer;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable UUID playerId() { return playerId; }
        public @NotNull String playerName() { return playerName; }
        public @Nullable Object nativePlayer() { return nativePlayer; }
    }

    /** Сообщение чата игрока (можно отменить). */
    public static final class Chat extends CancellableEvent {
        private final PlatformContext context;
        private final UUID playerId;
        private final String playerName;
        private final Object nativePlayer;
        private String message;

        public Chat(@NotNull PlatformContext context, @Nullable UUID playerId, @NotNull String playerName, @Nullable Object nativePlayer, @NotNull String message) {
            this.context = context;
            this.playerId = playerId;
            this.playerName = playerName == null ? "unknown" : playerName;
            this.nativePlayer = nativePlayer;
            this.message = message == null ? "" : message;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable UUID playerId() { return playerId; }
        public @NotNull String playerName() { return playerName; }
        public @Nullable Object nativePlayer() { return nativePlayer; }
        public @NotNull String message() { return message; }
        public void setMessage(@NotNull String message) { this.message = message == null ? "" : message; }
    }

    /** Игрок умер. */
    public static final class Death extends Event {
        private final PlatformContext context;
        private final UUID playerId;
        private final String playerName;
        private final Object nativePlayer;
        private final String deathMessage;

        public Death(@NotNull PlatformContext context, @Nullable UUID playerId, @NotNull String playerName, @Nullable Object nativePlayer, @Nullable String deathMessage) {
            this.context = context;
            this.playerId = playerId;
            this.playerName = playerName == null ? "unknown" : playerName;
            this.nativePlayer = nativePlayer;
            this.deathMessage = deathMessage == null ? "" : deathMessage;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable UUID playerId() { return playerId; }
        public @NotNull String playerName() { return playerName; }
        public @Nullable Object nativePlayer() { return nativePlayer; }
        public @NotNull String deathMessage() { return deathMessage; }
    }

    /** Игрок респавнится/возродился. */
    public static final class Respawn extends Event {
        private final PlatformContext context;
        private final UUID playerId;
        private final String playerName;
        private final Object nativePlayer;

        public Respawn(@NotNull PlatformContext context, @Nullable UUID playerId, @NotNull String playerName, @Nullable Object nativePlayer) {
            this.context = context;
            this.playerId = playerId;
            this.playerName = playerName == null ? "unknown" : playerName;
            this.nativePlayer = nativePlayer;
        }

        public @NotNull PlatformContext context() { return context; }
        public @Nullable UUID playerId() { return playerId; }
        public @NotNull String playerName() { return playerName; }
        public @Nullable Object nativePlayer() { return nativePlayer; }
    }
}
