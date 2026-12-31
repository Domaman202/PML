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
}
