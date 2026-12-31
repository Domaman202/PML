package ru.pml.core.world.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.Position;
import ru.pml.api.world.v1.WorldService;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * Базовая реализация {@link WorldService} с общей логикой.
 */
public abstract class AbstractWorldService implements WorldService {

    @Override
    public boolean isLoaded(@NotNull Identifier world) {
        Objects.requireNonNull(world, "world");
        for (Identifier w : worlds()) {
            if (world.equals(w)) return true;
        }
        return false;
    }

    @Override
    public @NotNull Optional<Identifier> defaultWorld() {
        Collection<Identifier> all = worlds();
        if (all == null || all.isEmpty()) return Optional.empty();
        return Optional.of(all.iterator().next());
    }

    @Override
    public @NotNull Optional<Position> spawn(@NotNull Identifier world) {
        Objects.requireNonNull(world, "world");
        return Optional.empty();
    }

    @Override
    public @NotNull Optional<Identifier> blockIdAt(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        return Optional.empty();
    }

    @Override
    public boolean setBlock(@NotNull Position position, @NotNull Identifier blockId) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(blockId, "blockId");
        return false;
    }

    @Override
    public long time(@NotNull Identifier world) {
        Objects.requireNonNull(world, "world");
        return 0L;
    }

    @Override
    public void time(@NotNull Identifier world, long value) {
        Objects.requireNonNull(world, "world");
    }

    @Override
    public boolean dropItem(@NotNull Position position, @NotNull ru.pml.api.inventory.v1.ItemStack stack) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(stack, "stack");
        return false;
    }

    @Override
    public @NotNull ru.pml.api.world.v1.WeatherType weather(@NotNull Identifier world) {
        Objects.requireNonNull(world, "world");
        return ru.pml.api.world.v1.WeatherType.CLEAR;
    }

    @Override
    public void weather(@NotNull Identifier world, @NotNull ru.pml.api.world.v1.WeatherType weather) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(weather, "weather");
    }
}
