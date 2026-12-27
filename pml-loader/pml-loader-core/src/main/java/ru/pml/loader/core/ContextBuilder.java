package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.core.lifecycle.v1.SimpleEventBus;
import ru.pml.loader.api.Capabilities;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.ModRegistry;
import ru.pml.loader.api.MutableModRegistry;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.Side;

/**
 * Сборка контекста: адаптер регистрирует только нужные ему сервисы.
 *
 * <p>По умолчанию регистрируются {@code Logger}, {@code EventBus} и
 * {@code ModRegistry}/{@code MutableModRegistry}. {@code IdentifierConverter}
 * намеренно не регистрируется по умолчанию: у core/runtime нет зависимости на
 * {@code api:base}, а конвертер платформозависим — его регистрирует адаптер
 * при необходимости (fallback, когда mixin-реализация Identifier недоступна).</p>
 */
public final class ContextBuilder {

    String platform = "unknown";
    String mcVersion = "unknown";
    Side side = Side.SERVER;
    Capabilities capabilities = Capabilities.none();
    ServiceRegistry services = new ServiceRegistry();
    MutableModRegistry modRegistry = new DefaultModRegistry();
    Object nativeHandle;

    public ContextBuilder() {
        registerDefaults(services);
    }

    private void registerDefaults(ServiceRegistry registry) {
        if (!registry.has(Logger.class)) {
            registry.register(Logger.class, new StreamLogger(System.out, System.err));
        }
        if (!registry.has(EventBus.class)) {
            registry.register(EventBus.class, new SimpleEventBus());
        }
        registerModRegistry(registry);
    }

    private void registerModRegistry(ServiceRegistry registry) {
        if (!registry.has(ModRegistry.class)) {
            registry.register(ModRegistry.class, modRegistry);
        }
        if (!registry.has(MutableModRegistry.class)) {
            ModRegistry custom = registry.get(ModRegistry.class);
            if (custom instanceof MutableModRegistry) {
                registry.register(MutableModRegistry.class, (MutableModRegistry) custom);
            } else {
                registry.register(MutableModRegistry.class, modRegistry);
            }
        }
    }

    /** Регистрирует сервис. @param type тип (не {@code null}) @param implementation реализация (не {@code null}) @return этот builder */
    public <T> @NotNull ContextBuilder service(@NotNull Class<T> type, @NotNull T implementation) {
        services.register(type, implementation);
        return this;
    }

    /** Заменяет реестр сервисов (с сохранением уже зарегистрированных по умолчанию). @param registry реестр (не {@code null}) @return этот builder */
    public @NotNull ContextBuilder services(@NotNull ServiceRegistry registry) {
        if (registry == null) {
            throw new IllegalArgumentException("Service registry is required");
        }
        registry.mergeFrom(this.services);
        this.services = registry;
        registerDefaults(registry);
        return this;
    }

    /** @param value id платформы @return этот builder */
    public @NotNull ContextBuilder platform(@NotNull String value) {
        this.platform = value;
        return this;
    }

    /** @param value версия Minecraft @return этот builder */
    public @NotNull ContextBuilder mcVersion(@NotNull String value) {
        this.mcVersion = value;
        return this;
    }

    /** @param value сторона @return этот builder */
    public @NotNull ContextBuilder side(@NotNull Side value) {
        this.side = value;
        return this;
    }

    /** @param value capabilities @return этот builder */
    public @NotNull ContextBuilder capabilities(@NotNull Capabilities value) {
        this.capabilities = value;
        return this;
    }

    /** @param value нативный handle платформы (может быть {@code null}) @return этот builder */
    public @NotNull ContextBuilder nativeHandle(@Nullable Object value) {
        this.nativeHandle = value;
        return this;
    }

    /** @return реестр сервисов (не {@code null}) */
    public @NotNull ServiceRegistry services() {
        return services;
    }

    /** Собирает контекст платформы. @return контекст (не {@code null}) */
    public @NotNull PlatformContext build() {
        // Обязательные поля проверяем здесь: сеттеры могут получить null.
        if (platform == null) {
            throw new IllegalArgumentException("Platform is required");
        }
        if (mcVersion == null) {
            throw new IllegalArgumentException("Minecraft version is required");
        }
        if (side == null) {
            throw new IllegalArgumentException("Side is required");
        }
        if (capabilities == null) {
            throw new IllegalArgumentException("Capabilities are required");
        }
        return new DefaultPlatformContext(this);
    }
}
