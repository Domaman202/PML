package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Простой менеджер per-player scoreboard состояния.
 */
@Stable
public final class PlayerScoreboards {
    private final DisplayService display;
    private final Text title;
    private final Map<UUID, ScoreboardState> states = new ConcurrentHashMap<UUID, ScoreboardState>();

    public PlayerScoreboards(@NotNull DisplayService display, @NotNull Text title) {
        this.display = Objects.requireNonNull(display, "display");
        this.title = Objects.requireNonNull(title, "title");
    }

    public @NotNull ScoreboardState state(@NotNull PlayerAudience player) {
        ScoreboardState existing = states.get(player.uniqueId());
        if (existing != null) return existing;
        ScoreboardState created = ScoreboardState.create(display.openSidebar(player, Sidebar.builder().title(title).build()));
        states.put(player.uniqueId(), created);
        return created;
    }

    public void remove(@NotNull UUID playerId) {
        states.remove(playerId);
    }

    public void clear() { states.clear(); }
}
