package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.loader.api.ServiceMissingException;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Реестр сервисов: адаптер регистрирует реализации, мод получает по интерфейсу. */
public final class ServiceRegistry {

    private final Map<Class<?>, Object> services;

    /**
     * Создаёт пустой реестр сервисов.
     */
    public ServiceRegistry() {
        this.services = new ConcurrentHashMap<Class<?>, Object>();
    }

    /**
     * Регистрирует сервис.
     *
     * @param type тип сервиса (не {@code null})
     * @param implementation реализация (не {@code null})
     * @param <T> тип сервиса
     * @throws IllegalArgumentException если аргументы {@code null}
     */
    public <T> void register(@NotNull Class<T> type, @NotNull T implementation) {
        if (type == null || implementation == null) {
            throw new IllegalArgumentException("Service type and implementation are required");
        }
        services.put(type, implementation);
    }

    /** Копирует отсутствующие регистрации — чтобы замена реестра не теряла сервисы. */
    public void mergeFrom(@Nullable ServiceRegistry other) {
        if (other == null) {
            return;
        }
        for (Map.Entry<Class<?>, Object> entry : other.services.entrySet()) {
            services.putIfAbsent(entry.getKey(), entry.getValue());
        }
    }

    /**
     * Возвращает обязательный сервис.
     *
     * @param type тип сервиса (не {@code null})
     * @param <T> тип сервиса
     * @return сервис (не {@code null})
     * @throws IllegalArgumentException если {@code type == null}
     * @throws ServiceMissingException если сервис не зарегистрирован
     */
    public <T> @NotNull T get(@NotNull Class<T> type) {
        if (type == null) {
            throw new IllegalArgumentException("Service type is required");
        }
        Object value = services.get(type);
        if (value == null) {
            throw new ServiceMissingException(type);
        }
        return type.cast(value);
    }

    /**
     * Ищет сервис.
     *
     * @param type тип сервиса (может быть {@code null})
     * @param <T> тип сервиса
     * @return optional сервиса (не {@code null})
     */
    public <T> @NotNull Optional<T> find(@Nullable Class<T> type) {
        if (type == null) {
            return Optional.empty();
        }
        Object value = services.get(type);
        return value == null ? Optional.<T>empty() : Optional.of(type.cast(value));
    }

    /**
     * Проверяет наличие сервиса.
     *
     * @param type тип сервиса (может быть {@code null})
     * @return {@code true}, если зарегистрирован
     */
    public boolean has(@Nullable Class<?> type) {
        return type != null && services.containsKey(type);
    }

    /** Снимок всех зарегистрированных типов сервисов. */
    public @NotNull Set<Class<?>> classes() {
        return Collections.unmodifiableSet(
                new LinkedHashSet<Class<?>>(services.keySet()));
    }
}
