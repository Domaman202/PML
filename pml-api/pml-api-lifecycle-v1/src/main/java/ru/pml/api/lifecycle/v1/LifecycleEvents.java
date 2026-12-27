package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.loader.api.PlatformContext;

/** Общие события жизненного цикла. */
public final class LifecycleEvents {

    private LifecycleEvents() {
    }

    public static final class Init extends Event {
        private final PlatformContext context;

        public Init(@NotNull PlatformContext context) {
            this.context = context;
        }

        /** @return контекст платформы (не {@code null}) */
        public @NotNull PlatformContext context() {
            return context;
        }
    }

    /** Публикуется перед перезагрузкой модов во время работы. */
    public static final class Reloading extends Event {
        private final PlatformContext context;

        public Reloading(@NotNull PlatformContext context) {
            this.context = context;
        }

        /** @return контекст платформы (не {@code null}) */
        public @NotNull PlatformContext context() {
            return context;
        }
    }

    /** Публикуется после успешной перезагрузки модов. */
    public static final class Reloaded extends Event {
        private final PlatformContext context;

        public Reloaded(@NotNull PlatformContext context) {
            this.context = context;
        }

        /** @return контекст платформы (не {@code null}) */
        public @NotNull PlatformContext context() {
            return context;
        }
    }

    public static final class Shutdown extends Event {
    }
}
