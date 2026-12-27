package ru.pml.core.display.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.display.v1.BossBar;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Простая in-memory реализация {@link DisplayService} для тестов и как базовая no-op логика.
 */
public class InMemoryDisplayService implements DisplayService {

    public static final class TabListEntry {
        private final Text header;
        private final Text footer;

        public TabListEntry(@NotNull Text header, @NotNull Text footer) {
            this.header = Objects.requireNonNull(header, "header");
            this.footer = Objects.requireNonNull(footer, "footer");
        }

        public @NotNull Text header() {
            return header;
        }

        public @NotNull Text footer() {
            return footer;
        }
    }

    private final Map<UUID, TabListEntry> tabLists = new LinkedHashMap<UUID, TabListEntry>();
    private final Map<UUID, Sidebar> sidebars = new LinkedHashMap<UUID, Sidebar>();
    private final List<InMemoryBossBar> bossBars = new ArrayList<InMemoryBossBar>();

    @Override
    public @NotNull BossBar createBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style) {
        InMemoryBossBar bar = new InMemoryBossBar(title, color, style);
        bossBars.add(bar);
        return bar;
    }

    @Override
    public void setTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer) {
        Objects.requireNonNull(player, "player");
        tabLists.put(player.uniqueId(), new TabListEntry(header, footer));
    }

    @Override
    public void setSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(sidebar, "sidebar");
        sidebars.put(player.uniqueId(), sidebar);
    }

    @Override
    public void removeSidebar(@NotNull PlayerAudience player) {
        Objects.requireNonNull(player, "player");
        sidebars.remove(player.uniqueId());
    }

    public @Nullable TabListEntry tabList(@NotNull UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return tabLists.get(playerId);
    }

    public @Nullable Sidebar sidebar(@NotNull UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return sidebars.get(playerId);
    }

    public @NotNull Map<UUID, TabListEntry> tabLists() {
        return Collections.unmodifiableMap(tabLists);
    }

    public @NotNull Map<UUID, Sidebar> sidebars() {
        return Collections.unmodifiableMap(sidebars);
    }

    public @NotNull List<InMemoryBossBar> bossBars() {
        return Collections.unmodifiableList(bossBars);
    }
}
