package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

final class FoliaDisplayService implements DisplayService {
    @Override
    public @NotNull ru.pml.api.display.v1.BossBar createBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style) {
        String t = (title == null ? Text.empty() : title).toPlain();
        BossBar bar = Bukkit.createBossBar(t, toColor(color), toStyle(style));
        return new PmlBossBar(bar, title == null ? Text.empty() : title, color, style);
    }

    @Override
    public void setTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer) {
        Player p = playerHandle(player);
        p.sendPlayerListHeaderAndFooter(FoliaTexts.toAdventure(header == null ? Text.empty() : header), FoliaTexts.toAdventure(footer == null ? Text.empty() : footer));
    }

    @Override
    public void setSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar) {
        Player p = playerHandle(player);
        org.bukkit.scoreboard.ScoreboardManager sm = Bukkit.getScoreboardManager();
        if (sm == null) return;
        org.bukkit.scoreboard.Scoreboard sb = sm.getNewScoreboard();
        org.bukkit.scoreboard.Objective obj = sb.registerNewObjective("pmlsb", "dummy", FoliaTexts.toAdventure(sidebar.title()));
        obj.setDisplaySlot(org.bukkit.scoreboard.DisplaySlot.SIDEBAR);
        int score = sidebar.lines().size();
        for (Text line : sidebar.lines()) {
            String s = line == null ? "" : line.toPlain();
            if (s.length() > 40) s = s.substring(0, 40);
            if (s.isEmpty()) s = " ";
            while (sb.getEntries().contains(s)) s = s + "§r";
            obj.getScore(s).setScore(score--);
        }
        p.setScoreboard(sb);
    }

    @Override
    public void removeSidebar(@NotNull PlayerAudience player) {
        Player p = playerHandle(player);
        org.bukkit.scoreboard.ScoreboardManager sm = Bukkit.getScoreboardManager();
        if (sm != null) p.setScoreboard(sm.getNewScoreboard());
    }

    private static Player playerHandle(PlayerAudience player) {
        Object h = player.handle();
        if (h instanceof Player) return (Player) h;
        throw new IllegalArgumentException("Folia PlayerAudience handle is not a Bukkit Player");
    }

    private static BarColor toColor(BossBarColor c) {
        if (c == null) return BarColor.WHITE;
        try { return BarColor.valueOf(c.name()); } catch (Exception e) { return BarColor.WHITE; }
    }
    private static BarStyle toStyle(BossBarStyle s) {
        if (s == null) return BarStyle.SOLID;
        switch (s) {
            case SEGMENTED_6: return BarStyle.SEGMENTED_6;
            case SEGMENTED_10: return BarStyle.SEGMENTED_10;
            case SEGMENTED_12: return BarStyle.SEGMENTED_12;
            case SEGMENTED_20: return BarStyle.SEGMENTED_20;
            case SOLID:
            default: return BarStyle.SOLID;
        }
    }

    private static final class PmlBossBar implements ru.pml.api.display.v1.BossBar {
        private final BossBar bar;
        private final Set<PlayerAudience> viewers = new LinkedHashSet<PlayerAudience>();
        private volatile Text title;
        private volatile BossBarColor color;
        private volatile BossBarStyle style;
        private volatile boolean removed = false;
        PmlBossBar(BossBar bar, Text title, BossBarColor color, BossBarStyle style) {
            this.bar = bar;
            this.title = title;
            this.color = color == null ? BossBarColor.WHITE : color;
            this.style = style == null ? BossBarStyle.SOLID : style;
            this.bar.setVisible(true);
        }
        @Override public @NotNull Text getTitle() { return title; }
        @Override public void setTitle(@NotNull Text title) { this.title = title == null ? Text.empty() : title; bar.setTitle(this.title.toPlain()); }
        @Override public float getProgress() { return (float) bar.getProgress(); }
        @Override public void setProgress(float progress) { bar.setProgress(Math.max(0.0, Math.min(1.0, (double) progress))); }
        @Override public @NotNull BossBarColor getColor() { return color; }
        @Override public void setColor(@NotNull BossBarColor color) { this.color = color == null ? BossBarColor.WHITE : color; bar.setColor(toColor(this.color)); }
        @Override public @NotNull BossBarStyle getStyle() { return style; }
        @Override public void setStyle(@NotNull BossBarStyle style) { this.style = style == null ? BossBarStyle.SOLID : style; bar.setStyle(toStyle(this.style)); }
        @Override public void addViewer(@NotNull PlayerAudience player) { Player p = playerHandle(player); bar.addPlayer(p); viewers.add(player); }
        @Override public void removeViewer(@NotNull PlayerAudience player) { Player p = playerHandle(player); bar.removePlayer(p); viewers.remove(player); }
        @Override public @NotNull Collection<PlayerAudience> viewers() { return new ArrayList<PlayerAudience>(viewers); }
        @Override public void clearViewers() { bar.removeAll(); viewers.clear(); }
        @Override public void remove() { removed = true; clearViewers(); bar.setVisible(false); }
    }
}
