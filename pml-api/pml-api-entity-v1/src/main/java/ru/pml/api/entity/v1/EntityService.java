package ru.pml.api.entity.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Сервис доступа к сущностям/игрокам.
 */
@Stable
public interface EntityService {
    /** Получает сервис из контекста или бросает исключение. */
    static @NotNull EntityService of(@NotNull PlatformContext ctx) { return ctx.service(EntityService.class); }

    /** Получает сервис из контекста, если зарегистрирован. */
    static @NotNull Optional<EntityService> optional(@NotNull PlatformContext ctx) { return ctx.optionalService(EntityService.class); }

    /** Онлайн-игроки. */
    @AnyThread
    @NotNull Collection<? extends Player> onlinePlayers();

    /** Найти онлайн-игрока по UUID. */
    @AnyThread
    @NotNull Optional<Player> player(@NotNull UUID uuid);

    /** Найти онлайн-игрока по имени (best-effort, обычно case-insensitive). */
    @AnyThread
    @NotNull Optional<Player> player(@NotNull String name);

    /** Найти сущность по UUID (включая игроков, если поддерживается). */
    @AnyThread
    @NotNull Optional<Entity> entity(@NotNull UUID uuid);

    /** Количество онлайн-игроков. */
    @AnyThread
    default int onlineCount() {
        return onlinePlayers().size();
    }
}
