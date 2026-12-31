package ru.pml.api.world.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.loader.api.PlatformContext;

import java.util.Collection;
import java.util.Optional;

/**
 * Переносимый сервис действий с мирами/локациями.
 */
@Stable
public interface WorldService {

    static @NotNull WorldService of(@NotNull PlatformContext ctx) {
        return ctx.service(WorldService.class);
    }

    static @NotNull Optional<WorldService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(WorldService.class);
    }

    /** Идентификаторы известных миров. */
    @AnyThread
    @NotNull Collection<Identifier> worlds();

    /** Идентификатор основного мира (если известен). */
    @AnyThread
    @NotNull Optional<Identifier> defaultWorld();

    /** @return {@code true}, если мир существует/загружен. */
    @AnyThread
    boolean isLoaded(@NotNull Identifier world);

    /** Точка спавна мира, если доступна. */
    @AnyThread
    @NotNull Optional<Position> spawn(@NotNull Identifier world);

    /** Телепортирует игрока в указанную позицию. */
    @AnyThread
    boolean teleport(@NotNull PlayerAudience player, @NotNull Position position);

    /**
     * Выполняет задачу в регионе/потоке, владеющем позицией.
     * Если региональное планирование недоступно, используется безопасный fallback.
     */
    @AnyThread
    void runAt(@NotNull Position position, @NotNull Runnable task);

    /** @return {@code true}, если текущий поток владеет регионом этой позиции. */
    @AnyThread
    boolean isOwnedByCurrentRegion(@NotNull Position position);

    /** Возвращает идентификатор блока в позиции (best-effort). */
    @AnyThread
    @NotNull Optional<Identifier> blockIdAt(@NotNull Position position);

    /** Устанавливает блок по идентификатору (best-effort). @return true если операция применена. */
    @AnyThread
    boolean setBlock(@NotNull Position position, @NotNull Identifier blockId);

    /** Возвращает игровое время мира (ticks, best-effort). */
    @AnyThread
    long time(@NotNull Identifier world);

    /** Устанавливает игровое время мира (best-effort). */
    @AnyThread
    void time(@NotNull Identifier world, long value);

    /** Спавнит предмет в мире (best-effort). */
    @AnyThread
    boolean dropItem(@NotNull Position position, @NotNull ItemStack stack);

    /** Текущая погода мира (best-effort). */
    @AnyThread
    @NotNull WeatherType weather(@NotNull Identifier world);

    /** Устанавливает погоду мира (best-effort). */
    @AnyThread
    void weather(@NotNull Identifier world, @NotNull WeatherType weather);
}
