package ru.pml.api.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;
import java.util.UUID;

/**
 * Сервис переносимого persistent data.
 *
 * <p>Контракт: данные изолированы по namespace ключа/id контекста. Реализация может хранить данные в файлах
 * или в нативном хранилище платформы, но API не раскрывает NBT/платформенные типы.</p>
 */
@Stable
public interface DataService {
    /** Получает сервис из контекста или бросает исключение, если он не зарегистрирован. */
    static @NotNull DataService of(@NotNull PlatformContext ctx) { return ctx.service(DataService.class); }

    /** Получает сервис из контекста, если он зарегистрирован. */
    static @NotNull Optional<DataService> optional(@NotNull PlatformContext ctx) { return ctx.optionalService(DataService.class); }

    /** @return глобальный контейнер (на весь сервер/клиентный инстанс). */
    @NotNull PersistentDataContainer global();

    /**
     * @param worldId идентификатор мира
     * @return контейнер мира
     */
    @NotNull PersistentDataContainer world(@NotNull Identifier worldId);

    /**
     * @param playerId UUID игрока
     * @return контейнер игрока
     */
    @NotNull PersistentDataContainer player(@NotNull UUID playerId);

    /**
     * Произвольный именованный контейнер (для расширений/будущих контекстов).
     *
     * @param scope namespace/область (обычно id мода)
     * @param key ключ внутри области
     */
    @NotNull PersistentDataContainer custom(@NotNull Identifier scope, @NotNull String key);

    /**
     * Сохраняет все dirty-контейнеры (best-effort в реализации, но метод может бросить IO/ошибку записи).
     *
     * @throws Exception ошибка сохранения
     */
    void flush() throws Exception;
}
