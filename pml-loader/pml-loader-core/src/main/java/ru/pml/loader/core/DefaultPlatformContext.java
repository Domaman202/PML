package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.loader.api.Capabilities;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.Side;

import java.util.Optional;
import java.util.Set;

/** Неизменяемый {@link PlatformContext}, собираемый из {@link ContextBuilder}. */
public final class DefaultPlatformContext implements PlatformContext {

    private final String platform;
    private final String mcVersion;
    private final Side side;
    private final Capabilities capabilities;
    private final ServiceRegistry services;
    private final Object nativeHandle;

    /** Создаёт контекст из builder. @param b builder (не {@code null}) */
    public DefaultPlatformContext(@NotNull ContextBuilder b) {
        this.platform = b.platform;
        this.mcVersion = b.mcVersion;
        this.side = b.side;
        this.capabilities = b.capabilities;
        this.services = b.services;
        this.nativeHandle = b.nativeHandle;
    }

    @Override
    public @NotNull String platform() {
        return platform;
    }

    @Override
    public @NotNull String mcVersion() {
        return mcVersion;
    }

    @Override
    public @NotNull Side side() {
        return side;
    }

    @Override
    public @NotNull Capabilities capabilities() {
        return capabilities;
    }

    @Override
    public <T> @NotNull T service(@NotNull Class<T> type) {
        return services.get(type);
    }

    @Override
    public <T> @NotNull Optional<T> optionalService(@NotNull Class<T> type) {
        return services.find(type);
    }

    @Override
    public @NotNull Set<Class<?>> services() {
        return services.classes();
    }

    @Override
    public @Nullable Object nativeHandle() {
        return nativeHandle;
    }
}
