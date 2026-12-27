package ru.pml.api.lifecycle.v1;

import ru.pml.api.base.Stable;
import org.jetbrains.annotations.NotNull;
import ru.pml.loader.api.PlatformContext;

/** Клиентские события — симметрия {@link ServerEvents} для клиентской стороны. */
@Stable
public final class ClientEvents {

    private ClientEvents() {
    }

    /** Клиент готов: все моды уже получили {@code onClientStart}. */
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

    /** Клиентский тик; публикуется адаптером. */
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
}
