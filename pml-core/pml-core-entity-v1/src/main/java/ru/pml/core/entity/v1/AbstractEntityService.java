package ru.pml.core.entity.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.entity.v1.Entity;
import ru.pml.api.entity.v1.EntityService;
import ru.pml.api.entity.v1.Player;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Базовая реализация {@link EntityService} с общей логикой поиска игроков.
 */
public abstract class AbstractEntityService implements EntityService {

    @Override
    public @NotNull Optional<Player> player(@NotNull UUID uuid) {
        Objects.requireNonNull(uuid, "uuid");
        for (Player p : onlinePlayers()) {
            if (uuid.equals(p.uniqueId())) return Optional.<Player>of(p);
        }
        return Optional.empty();
    }

    @Override
    public @NotNull Optional<Player> player(@NotNull String name) {
        Objects.requireNonNull(name, "name");
        String needle = name.toLowerCase(Locale.ROOT);
        for (Player p : onlinePlayers()) {
            String n = p.name();
            if (n != null && n.toLowerCase(Locale.ROOT).equals(needle)) return Optional.<Player>of(p);
        }
        return Optional.empty();
    }

    @Override
    public @NotNull Optional<Entity> entity(@NotNull UUID uuid) {
        Optional<Player> p = player(uuid);
        if (p.isPresent()) return Optional.<Entity>of(p.get());
        return Optional.empty();
    }
}
