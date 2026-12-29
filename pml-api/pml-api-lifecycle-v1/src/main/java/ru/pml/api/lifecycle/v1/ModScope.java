package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Objects;
import java.util.Optional;

/**
 * Scope жизненного цикла мода/компонента.
 *
 * <p>Упрощает регистрацию ресурсов (listeners/задачи/handles) и их автоматическую очистку
 * при {@link #close()} (например, на reload/shutdown).</p>
 */
@Stable
public final class ModScope implements TaskGroup {
    private final TaskGroup group;
    private final EventBus bus;

    private ModScope(@NotNull TaskGroup group, EventBus bus) {
        this.group = Objects.requireNonNull(group, "group");
        this.bus = bus;
    }

    /** Создаёт scope без привязанного EventBus (listeners регистрируются вручную через overload с bus). */
    public static @NotNull ModScope create() {
        return new ModScope(TaskGroup.create(), null);
    }

    /** Создаёт scope с привязанным EventBus. */
    public static @NotNull ModScope create(@NotNull EventBus bus) {
        return new ModScope(TaskGroup.create(), Objects.requireNonNull(bus, "bus"));
    }

    /** Создаёт scope, беря EventBus из контекста (если доступен). */
    public static @NotNull ModScope create(@NotNull PlatformContext ctx) {
        Objects.requireNonNull(ctx, "ctx");
        EventBus bus = null;
        try {
            Optional<EventBus> opt = ctx.optionalService(EventBus.class);
            if (opt != null && opt.isPresent()) bus = opt.get();
        } catch (Throwable ignored) {
        }
        return new ModScope(TaskGroup.create(), bus);
    }

    /** Регистрирует listener в привязанном EventBus. */
    @AnyThread
    public <T extends Event> @NotNull Subscription listen(@NotNull Class<T> type,
                                                          @NotNull EventPriority priority,
                                                          @NotNull EventBus.Listener<T> listener) {
        return listen(requireBus(), type, priority, listener);
    }

    /** Регистрирует listener в привязанном EventBus (NORMAL). */
    @AnyThread
    public <T extends Event> @NotNull Subscription listen(@NotNull Class<T> type,
                                                          @NotNull EventBus.Listener<T> listener) {
        return listen(type, EventPriority.NORMAL, listener);
    }

    @Override
    public <T extends Event> @NotNull Subscription listen(@NotNull EventBus bus,
                                                          @NotNull Class<T> type,
                                                          @NotNull EventPriority priority,
                                                          @NotNull EventBus.Listener<T> listener) {
        return group.listen(bus, type, priority, listener);
    }

    @Override
    public @NotNull <T extends AutoCloseable> T track(@NotNull T closeable) {
        return group.track(closeable);
    }

    @Override
    public void onClose(@NotNull Runnable hook) {
        group.onClose(hook);
    }

    @Override
    public boolean isClosed() {
        return group.isClosed();
    }

    @Override
    public void close() {
        group.close();
    }

    private @NotNull EventBus requireBus() {
        if (bus == null) throw new IllegalStateException("ModScope has no EventBus; use listen(bus, ...) or create(ctx)/create(bus)");
        return bus;
    }
}
