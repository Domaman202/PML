package ru.pml.core.server.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.text.v1.Text;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Базовая реализация {@link ServerService} с общей логикой broadcast/поиска игроков.
 */
public abstract class AbstractServerService implements ServerService {

    @Override
    public void broadcast(@NotNull Text message) {
        Objects.requireNonNull(message, "message");
        Audience console = console();
        if (console != null) {
            console.sendMessage(message);
        }
        for (Audience audience : onlinePlayersSafe()) {
            if (audience != null) {
                audience.sendMessage(message);
            }
        }
    }

    @Override
    public void broadcast(@NotNull String message) {
        Objects.requireNonNull(message, "message");
        broadcast(Text.literal(message));
    }

    @Override
    public int onlineCount() {
        return onlinePlayersSafe().size();
    }

    @Override
    public @NotNull Optional<Audience> player(@NotNull String name) {
        Objects.requireNonNull(name, "name");
        for (Audience audience : onlinePlayersSafe()) {
            if (audience == null) continue;
            String n = audience.name();
            if (n != null && n.equalsIgnoreCase(name)) {
                return Optional.<Audience>of(audience);
            }
        }
        return Optional.empty();
    }

    @Override
    public @NotNull Optional<Audience> player(@NotNull UUID uuid) {
        Objects.requireNonNull(uuid, "uuid");
        for (Audience audience : onlinePlayersSafe()) {
            if (audience instanceof PlayerAudience) {
                PlayerAudience player = (PlayerAudience) audience;
                if (uuid.equals(player.uniqueId())) {
                    return Optional.<Audience>of(player);
                }
            }
        }
        return Optional.empty();
    }

    protected @NotNull Collection<? extends Audience> onlinePlayersSafe() {
        Collection<? extends Audience> players = onlinePlayers();
        if (players == null) {
            throw new IllegalStateException("onlinePlayers() returned null");
        }
        return players;
    }
}
