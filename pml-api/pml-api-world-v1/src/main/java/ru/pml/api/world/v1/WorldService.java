package ru.pml.api.world.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.loader.api.PlatformContext;

import java.util.Collection;
import java.util.Optional;

/**
 * Portable world/location actions.
 */
@Stable
public interface WorldService {

    static @NotNull WorldService of(@NotNull PlatformContext ctx) {
        return ctx.service(WorldService.class);
    }

    static @NotNull Optional<WorldService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(WorldService.class);
    }

    /** Known world names/identifiers. */
    @AnyThread
    @NotNull Collection<String> worlds();

    /** Default/main world name if known. */
    @AnyThread
    @NotNull Optional<String> defaultWorld();

    /** @return true if world exists/is loaded. */
    @AnyThread
    boolean isLoaded(@NotNull String world);

    /** Spawn position for world, if available. */
    @AnyThread
    @NotNull Optional<Position> spawn(@NotNull String world);

    /** Teleports player to position. */
    @AnyThread
    boolean teleport(@NotNull PlayerAudience player, @NotNull Position position);

    /**
     * Executes task at the location/region owning the position.
     * Falls back to global/main execution when region scheduling is unavailable.
     */
    @AnyThread
    void runAt(@NotNull Position position, @NotNull Runnable task);

    /** @return true if current thread owns the region for this position. */
    @AnyThread
    boolean isOwnedByCurrentRegion(@NotNull Position position);
}
