package ru.pml.core.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.display.v1.BossBar;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

/**
 * No-op реализация {@link DisplayService}.
 */
public final class NoopDisplayService implements DisplayService {

    public static final NoopDisplayService INSTANCE = new NoopDisplayService();

    @Override
    public @NotNull BossBar createBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style) {
        return new InMemoryBossBar(title, color, style);
    }

    @Override
    public void setTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer) {
        // no-op
    }

    @Override
    public void setSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar) {
        // no-op
    }

    @Override
    public void removeSidebar(@NotNull PlayerAudience player) {
        // no-op
    }
}
