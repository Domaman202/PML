package ru.pml.api.entity.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.loader.api.PlatformContext;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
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

    /** Найти игрока по переносимому PlayerAudience (best-effort). */
    @AnyThread
    default @NotNull Optional<Player> player(@NotNull PlayerAudience audience) {
        if (audience == null) return Optional.empty();
        return player(audience.uniqueId());
    }

    /** Игроки в указанном мире (best-effort). */
    @AnyThread
    default @NotNull Collection<? extends Player> players(@NotNull Identifier worldId) {
        if (worldId == null) return Collections.emptyList();
        List<Player> out = new ArrayList<Player>();
        for (Player p : onlinePlayers()) {
            Optional<Identifier> wid = p.worldId();
            if (wid.isPresent() && worldId.equals(wid.get())) out.add(p);
        }
        return out;
    }

    /** Спавнит сущность по типу в позиции (best-effort). */
    @AnyThread
    default @NotNull Optional<Entity> spawn(@NotNull Identifier entityType, @NotNull ru.pml.api.server.v1.Position position) {
        return Optional.empty();
    }

    /** Количество онлайн-игроков. */
    @AnyThread
    default int onlineCount() {
        return onlinePlayers().size();
    }
}
