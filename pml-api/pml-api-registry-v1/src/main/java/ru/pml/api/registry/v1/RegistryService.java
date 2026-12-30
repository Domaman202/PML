package ru.pml.api.registry.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Collection;
import java.util.Collections;
import java.util.Optional;

/**
 * Доступ к портируемым реестрам/регистрации.
 *
 * <p>Поддержка конкретных реестров зависит от платформы/адаптера.
 * Неподдерживаемые операции должны бросать {@link UnsupportedOperationException} или возвращать Optional.empty().</p>
 */
@Stable
public interface RegistryService {
    static @NotNull RegistryService of(@NotNull PlatformContext ctx) { return ctx.service(RegistryService.class); }
    static @NotNull Optional<RegistryService> optional(@NotNull PlatformContext ctx) { return ctx.optionalService(RegistryService.class); }

    /** Получить регистратор для реестра (если регистрация поддерживается). */
    <T> @NotNull Optional<Registrar<T>> registrar(@NotNull Identifier registryId);

    /** Получить read-only view реестра (если доступен). */
    <T> @NotNull Optional<RegistryView<T>> registry(@NotNull Identifier registryId);

    /** @return true если регистрация в этот реестр поддерживается сейчас. */
    default boolean supportsRegistration(@NotNull Identifier registryId) { return registrar(registryId).isPresent(); }

    default <T> @NotNull Registrar<T> registrarOrThrow(@NotNull Identifier registryId) {
        Optional<Registrar<T>> r = registrar(registryId);
        if (!r.isPresent()) throw new UnsupportedOperationException("Registry registration is not supported: " + registryId);
        return r.get();
    }

    default <T> @NotNull RegistryView<T> registryOrThrow(@NotNull Identifier registryId) {
        Optional<RegistryView<T>> r = registry(registryId);
        if (!r.isPresent()) throw new UnsupportedOperationException("Registry view is not available: " + registryId);
        return r.get();
    }

    /** Известные реестры (snapshot; может быть пустым). */
    default @NotNull Collection<Identifier> registries() { return Collections.emptyList(); }

    /** Удобный доступ по типизированному ключу записи. */
    default <T> @NotNull Optional<T> get(@NotNull ResourceKey<T> key) {
        if (key == null) return Optional.empty();
        Optional<RegistryView<T>> view = registry(key.registry());
        if (!view.isPresent()) return Optional.empty();
        return view.get().get(key.id());
    }
}
