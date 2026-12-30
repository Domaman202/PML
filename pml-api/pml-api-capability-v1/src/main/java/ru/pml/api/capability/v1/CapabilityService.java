package ru.pml.api.capability.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Сервис регистрации/поиска capabilities.
 *
 * <p>Провайдеры проверяются реализацией в порядке её контракта (для {@code SimpleCapabilityService} — LIFO).</p>
 */
@Stable
public interface CapabilityService {
    /** Получает сервис из контекста или бросает исключение, если он не зарегистрирован. */
    static @NotNull CapabilityService of(@NotNull PlatformContext ctx) { return ctx.service(CapabilityService.class); }

    /** Получает сервис из контекста, если он зарегистрирован. */
    static @NotNull Optional<CapabilityService> optional(@NotNull PlatformContext ctx) { return ctx.optionalService(CapabilityService.class); }

    /** Регистрирует провайдер. */
    void registerProvider(@NotNull CapabilityProvider provider);

    /** Удаляет провайдер. @return true если провайдер был зарегистрирован */
    boolean unregisterProvider(@NotNull CapabilityProvider provider);

    /**
     * Ищет capability для цели.
     *
     * @param capability capability-ключ
     * @param target цель
     * @param side сторона/контекст (nullable)
     * @return найденная capability или {@link Optional#empty()}
     */
    <T> @NotNull Optional<T> get(@NotNull Capability<T> capability, @NotNull Object target, @Nullable Object side);

    /** Упрощённый lookup без side-контекста. */
    default <T> @NotNull Optional<T> get(@NotNull Capability<T> capability, @NotNull Object target) {
        return get(capability, target, null);
    }
}
