package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.loader.api.PlatformContext;

/** Серверные события — самый надёжный общий знаменатель платформ. */
public final class ServerEvents {

    private ServerEvents() {
    }

    public static final class Ready extends Event {
        private final PlatformContext context;

        public Ready(@NotNull PlatformContext context) {
            this.context = context;
        }

        /** @return контекст платформы (не {@code null}) */
        public @NotNull PlatformContext context() {
            return context;
        }
    }

    public static final class Tick extends Event {
        private final PlatformContext context;
        private final long tick;

        public Tick(PlatformContext context, long tick) {
            this.context = context;
            this.tick = tick;
        }

        /** @return контекст платформы (не {@code null}) */
        public @NotNull PlatformContext context() {
            return context;
        }

        public long tick() {
            return tick;
        }
    }

    /** Сервер полностью запущен. */
    public static final class Started extends Event {
        private final PlatformContext context;

        public Started(@NotNull PlatformContext context) {
            this.context = context;
        }

        public @NotNull PlatformContext context() { return context; }
    }

    /** Отмена может отложить остановку сервера (если платформа поддерживает). */
    public static final class Stopping extends CancellableEvent {
        private final PlatformContext context;
        public Stopping() { this.context = null; }
        public Stopping(@NotNull PlatformContext context) { this.context = context; }
        public PlatformContext context() { return context; }
    }

    /** Сервер остановлен. */
    public static final class Stopped extends Event {
        private final PlatformContext context;
        public Stopped() { this.context = null; }
        public Stopped(@NotNull PlatformContext context) { this.context = context; }
        public PlatformContext context() { return context; }
    }
}
