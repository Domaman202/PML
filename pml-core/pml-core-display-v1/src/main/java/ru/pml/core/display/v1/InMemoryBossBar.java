package ru.pml.core.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.display.v1.BossBar;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Простая in-memory реализация {@link BossBar} для тестов/базовой логики.
 */
public class InMemoryBossBar implements BossBar {

    private Text title;
    private float progress;
    private BossBarColor color;
    private BossBarStyle style;
    private final Set<PlayerAudience> viewers = new LinkedHashSet<PlayerAudience>();
    private boolean removed;

    public InMemoryBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style) {
        this.title = Objects.requireNonNull(title, "title");
        this.color = Objects.requireNonNull(color, "color");
        this.style = Objects.requireNonNull(style, "style");
        this.progress = 1.0f;
    }

    @Override
    public @NotNull Text getTitle() {
        return title;
    }

    @Override
    public void setTitle(@NotNull Text title) {
        this.title = Objects.requireNonNull(title, "title");
    }

    @Override
    public float getProgress() {
        return progress;
    }

    @Override
    public void setProgress(float progress) {
        if (progress < 0.0f) {
            this.progress = 0.0f;
        } else if (progress > 1.0f) {
            this.progress = 1.0f;
        } else {
            this.progress = progress;
        }
    }

    @Override
    public @NotNull BossBarColor getColor() {
        return color;
    }

    @Override
    public void setColor(@NotNull BossBarColor color) {
        this.color = Objects.requireNonNull(color, "color");
    }

    @Override
    public @NotNull BossBarStyle getStyle() {
        return style;
    }

    @Override
    public void setStyle(@NotNull BossBarStyle style) {
        this.style = Objects.requireNonNull(style, "style");
    }

    @Override
    public void addViewer(@NotNull PlayerAudience player) {
        viewers.add(Objects.requireNonNull(player, "player"));
    }

    @Override
    public void removeViewer(@NotNull PlayerAudience player) {
        viewers.remove(Objects.requireNonNull(player, "player"));
    }

    @Override
    public @NotNull Collection<PlayerAudience> viewers() {
        return Collections.unmodifiableSet(viewers);
    }

    @Override
    public void clearViewers() {
        viewers.clear();
    }

    @Override
    public void remove() {
        removed = true;
        viewers.clear();
    }

    public boolean isRemoved() {
        return removed;
    }
}
