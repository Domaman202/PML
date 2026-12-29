package ru.pml.adapter.loader.folia.mc_26_1_2;

import me.catcoder.sidebar.ProtocolSidebar;
import me.catcoder.sidebar.text.provider.AdventureTextProvider;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.display.v1.LiveSidebar;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class FoliaDisplayService implements DisplayService {
    private final Plugin plugin;
    private final Map<UUID, me.catcoder.sidebar.Sidebar<Component>> sidebars = new ConcurrentHashMap<UUID, me.catcoder.sidebar.Sidebar<Component>>();
    private final boolean adventureBossBarAvailable;

    FoliaDisplayService(@NotNull Plugin plugin) {
        this.plugin = plugin;
        this.adventureBossBarAvailable = detectAdventureBossBar();
        ru.pml.loader.api.Logger.get("DISPLAY").info("[PML] BossBar backend: " + (adventureBossBarAvailable ? "Adventure" : "Bukkit"));
    }

    private static boolean detectAdventureBossBar() {
        try {
            Class<?> adv = Class.forName("net.kyori.adventure.bossbar.BossBar");
            // Paper/Folia Player#showBossBar/hideBossBar
            Player.class.getMethod("showBossBar", adv);
            Player.class.getMethod("hideBossBar", adv);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public @NotNull ru.pml.api.display.v1.BossBar createBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style) {
        Text t = title == null ? Text.empty() : title;
        BossBarColor c = color == null ? BossBarColor.WHITE : color;
        BossBarStyle st = style == null ? BossBarStyle.SOLID : style;
        if (adventureBossBarAvailable) {
            return new AdventurePmlBossBar(plugin, t, c, st);
        }
        BossBar bar = Bukkit.createBossBar(t.toPlain(), toColor(c), toStyle(st));
        return new BukkitPmlBossBar(plugin, bar, t, c, st);
    }

    @Override
    public void setTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer) {
        Player p = playerHandle(player);
        final Text h = header == null ? Text.empty() : header;
        final Text f = footer == null ? Text.empty() : footer;
        runOnPlayer(p, () -> p.sendPlayerListHeaderAndFooter(FoliaTexts.toAdventure(h), FoliaTexts.toAdventure(f)));
    }

    @Override
    public void setSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar) {
        Player p = playerHandle(player);
        final Sidebar sbDef = sidebar;
        runOnPlayer(p, () -> {
            try {
                removeSidebarInternal(p);
                Component title = FoliaTexts.toAdventure(sbDef.title());
                me.catcoder.sidebar.Sidebar<Component> sb = ProtocolSidebar.newSidebar(title, plugin, new AdventureTextProvider());
                for (Text line : sbDef.lines()) {
                    Component c = FoliaTexts.toAdventure(line == null ? Text.empty() : line);
                    sb.addLine(c);
                }
                sidebars.put(p.getUniqueId(), sb);
                sb.addViewer(p);
            } catch (Throwable t) {
                ru.pml.loader.api.Logger.get("DISPLAY").warn("Sidebar update failed: " + t);
            }
        });
    }

    @Override
    public void removeSidebar(@NotNull PlayerAudience player) {
        Player p = playerHandle(player);
        runOnPlayer(p, () -> removeSidebarInternal(p));
    }

    @Override
    public @NotNull LiveSidebar openSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar) {
        Player p = playerHandle(player);
        return new FoliaLiveSidebar(plugin, p, sidebar, this);
    }

    private void removeSidebarInternal(Player p) {
        me.catcoder.sidebar.Sidebar<Component> old = sidebars.remove(p.getUniqueId());
        if (old == null) return;
        try { old.removeViewer(p); } catch (Throwable ignored) {}
        try {
            // ProtocolSidebar has no explicit destroy(); removeViewer is enough.
        } catch (Throwable ignored) {}
    }

    private void runOnPlayer(@NotNull Player player, @NotNull Runnable task) {
        FoliaCompat.runOnPlayer(plugin, player, task);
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

    private static net.kyori.adventure.bossbar.BossBar.Color toAdventureColor(BossBarColor c) {
        if (c == null) return net.kyori.adventure.bossbar.BossBar.Color.WHITE;
        try { return net.kyori.adventure.bossbar.BossBar.Color.valueOf(c.name()); }
        catch (Exception e) { return net.kyori.adventure.bossbar.BossBar.Color.WHITE; }
    }

    private static net.kyori.adventure.bossbar.BossBar.Overlay toAdventureOverlay(BossBarStyle s) {
        if (s == null) return net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS;
        switch (s) {
            case SEGMENTED_6: return net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_6;
            case SEGMENTED_10: return net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_10;
            case SEGMENTED_12: return net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_12;
            case SEGMENTED_20: return net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_20;
            case SOLID:
            default: return net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS;
        }
    }

    private final class FoliaLiveSidebar implements LiveSidebar {
        private final Plugin plugin;
        private final Player player;
        private me.catcoder.sidebar.Sidebar<Component> sb;
        private final java.util.List<me.catcoder.sidebar.SidebarLine<Component>> lineHandles = new java.util.ArrayList<me.catcoder.sidebar.SidebarLine<Component>>();
        private Text title;
        private final java.util.List<Text> lines = new java.util.ArrayList<Text>();
        private boolean removed;

        FoliaLiveSidebar(Plugin plugin, Player player, Sidebar initial, FoliaDisplayService owner) {
            this.plugin = plugin;
            this.player = player;
            Sidebar init = initial == null ? Sidebar.of(Text.empty()) : initial;
            this.title = init.title();
            this.lines.addAll(init.lines());
            runOnPlayer(player, () -> {
                synchronized (FoliaLiveSidebar.this) {
                    if (removed) return;
                    owner.removeSidebarInternal(player);
                    rebuildLinesLocked(); // creates sidebar + adds viewer
                }
            });
        }

        @Override public synchronized @NotNull Text title() { return title; }

        @Override
        public synchronized void setTitle(@NotNull Text title) {
            this.title = title == null ? Text.empty() : title;
            if (removed || sb == null) return;
            final Component c = FoliaTexts.toAdventure(this.title);
            runOnPlayer(player, () -> { synchronized (FoliaLiveSidebar.this) { if (!removed && sb != null) sb.setTitle(c); } });
        }

        @Override
        public synchronized @NotNull java.util.List<Text> lines() {
            return java.util.Collections.unmodifiableList(new java.util.ArrayList<Text>(lines));
        }

        @Override
        public synchronized void setLine(int index, @NotNull Text line) {
            if (removed) return;
            if (index < 0 || index >= lines.size()) throw new IndexOutOfBoundsException("sidebar line index: " + index);
            lines.set(index, line == null ? Text.empty() : line);
            if (sb == null) return;
            runOnPlayer(player, () -> { synchronized (FoliaLiveSidebar.this) { if (!removed && sb != null) rebuildLinesLocked(); } });
        }

        @Override
        public synchronized void addLine(@NotNull Text line) {
            if (removed) return;
            Text t = line == null ? Text.empty() : line;
            lines.add(t);
            if (sb == null) return; // will be rebuilt when sidebar is initialized
            final Component c = FoliaTexts.toAdventure(t);
            runOnPlayer(player, () -> {
                synchronized (FoliaLiveSidebar.this) {
                    if (removed || sb == null) return;
                    me.catcoder.sidebar.SidebarLine<Component> h = sb.addLine(c);
                    lineHandles.add(h);
                }
            });
        }

        @Override
        public synchronized void removeLine(int index) {
            if (removed) return;
            if (index < 0 || index >= lines.size()) throw new IndexOutOfBoundsException("sidebar line index: " + index);
            lines.remove(index);
            if (sb == null) return;
            runOnPlayer(player, () -> { synchronized (FoliaLiveSidebar.this) { if (!removed && sb != null) rebuildLinesLocked(); } });
        }

        @Override
        public synchronized void clearLines() {
            if (removed) return;
            lines.clear();
            if (sb == null) return;
            runOnPlayer(player, () -> { synchronized (FoliaLiveSidebar.this) { if (!removed && sb != null) rebuildLinesLocked(); } });
        }

        @Override
        public synchronized void setLines(@NotNull java.util.Collection<? extends Text> newLines) {
            if (removed) return;
            lines.clear();
            if (newLines != null) {
                for (Text line : newLines) lines.add(line == null ? Text.empty() : line);
            }
            if (sb == null) return;
            runOnPlayer(player, () -> { synchronized (FoliaLiveSidebar.this) { if (!removed && sb != null) rebuildLinesLocked(); } });
        }

        @Override
        public synchronized void remove() {
            if (removed) return;
            removed = true;
            runOnPlayer(player, () -> {
                synchronized (FoliaLiveSidebar.this) {
                    try {
                        me.catcoder.sidebar.Sidebar<Component> old = sidebars.get(player.getUniqueId());
                        if (old == sb) sidebars.remove(player.getUniqueId());
                        if (sb != null) sb.removeViewer(player);
                    } catch (Throwable ignored) {}
                }
            });
        }

        @Override
        public synchronized boolean isRemoved() { return removed; }

        @Override
        public synchronized @NotNull Sidebar snapshot() {
            return Sidebar.of(title, new java.util.ArrayList<Text>(lines));
        }

        private void rebuildLinesLocked() {
            // Recreate sidebar for reliability (ProtocolSidebar line updates can desync on Folia).
            try {
                me.catcoder.sidebar.Sidebar<Component> old = sidebars.get(player.getUniqueId());
                if (old == sb) sidebars.remove(player.getUniqueId());
                if (sb != null) { try { sb.removeViewer(player); } catch (Throwable ignored) {} }
            } catch (Throwable ignored) {}
            lineHandles.clear();
            sb = ProtocolSidebar.newSidebar(FoliaTexts.toAdventure(title == null ? Text.empty() : title), plugin, new AdventureTextProvider());
            for (Text line : lines) {
                try {
                    lineHandles.add(sb.addLine(FoliaTexts.toAdventure(line == null ? Text.empty() : line)));
                } catch (Throwable ignored) {}
            }
            sidebars.put(player.getUniqueId(), sb);
            try { sb.addViewer(player); } catch (Throwable ignored) {}
        }
    }

    private static final class AdventurePmlBossBar implements ru.pml.api.display.v1.BossBar {
        private final Plugin plugin;
        private final net.kyori.adventure.bossbar.BossBar bar;
        private final Set<PlayerAudience> viewers = new LinkedHashSet<PlayerAudience>();
        private volatile Text title;
        private volatile BossBarColor color;
        private volatile BossBarStyle style;

        AdventurePmlBossBar(Plugin plugin, Text title, BossBarColor color, BossBarStyle style) {
            this.plugin = plugin;
            this.title = title == null ? Text.empty() : title;
            this.color = color == null ? BossBarColor.WHITE : color;
            this.style = style == null ? BossBarStyle.SOLID : style;
            this.bar = net.kyori.adventure.bossbar.BossBar.bossBar(
                    FoliaTexts.toAdventure(this.title),
                    1.0f,
                    toAdventureColor(this.color),
                    toAdventureOverlay(this.style)
            );
        }

        private void runOnPlayer(Player p, Runnable task) {
            FoliaCompat.runOnPlayer(plugin, p, task);
        }

        @Override public @NotNull Text getTitle() { return title; }
        @Override public void setTitle(@NotNull Text title) {
            this.title = title == null ? Text.empty() : title;
            bar.name(FoliaTexts.toAdventure(this.title));
        }
        @Override public float getProgress() { return bar.progress(); }
        @Override public void setProgress(float progress) { bar.progress(Math.max(0.0f, Math.min(1.0f, progress))); }
        @Override public @NotNull BossBarColor getColor() { return color; }
        @Override public void setColor(@NotNull BossBarColor color) {
            this.color = color == null ? BossBarColor.WHITE : color;
            bar.color(toAdventureColor(this.color));
        }
        @Override public @NotNull BossBarStyle getStyle() { return style; }
        @Override public void setStyle(@NotNull BossBarStyle style) {
            this.style = style == null ? BossBarStyle.SOLID : style;
            bar.overlay(toAdventureOverlay(this.style));
        }
        @Override public void addViewer(@NotNull PlayerAudience player) {
            Player p = playerHandle(player);
            viewers.add(player);
            runOnPlayer(p, () -> p.showBossBar(bar));
        }
        @Override public void removeViewer(@NotNull PlayerAudience player) {
            Player p = playerHandle(player);
            viewers.remove(player);
            runOnPlayer(p, () -> p.hideBossBar(bar));
        }
        @Override public @NotNull Collection<PlayerAudience> viewers() { return new ArrayList<PlayerAudience>(viewers); }
        @Override public void clearViewers() {
            for (PlayerAudience v : new ArrayList<PlayerAudience>(viewers)) {
                Object h = v.handle();
                if (h instanceof Player) runOnPlayer((Player) h, () -> ((Player) h).hideBossBar(bar));
            }
            viewers.clear();
        }
        @Override public void remove() { clearViewers(); }
    }

    /** Fallback for servers/platforms without Adventure bossbar API. */
    private static final class BukkitPmlBossBar implements ru.pml.api.display.v1.BossBar {
        private final Plugin plugin;
        private final BossBar bar;
        private final Set<PlayerAudience> viewers = new LinkedHashSet<PlayerAudience>();
        private volatile Text title;
        private volatile BossBarColor color;
        private volatile BossBarStyle style;
        BukkitPmlBossBar(Plugin plugin, BossBar bar, Text title, BossBarColor color, BossBarStyle style) {
            this.plugin = plugin;
            this.bar = bar;
            this.title = title;
            this.color = color == null ? BossBarColor.WHITE : color;
            this.style = style == null ? BossBarStyle.SOLID : style;
            this.bar.setVisible(true);
        }

        private void runOnPlayer(Player p, Runnable task) {
            FoliaCompat.runOnPlayer(plugin, p, task);
        }

        @Override public @NotNull Text getTitle() { return title; }
        @Override public void setTitle(@NotNull Text title) { this.title = title == null ? Text.empty() : title; bar.setTitle(this.title.toPlain()); }
        @Override public float getProgress() { return (float) bar.getProgress(); }
        @Override public void setProgress(float progress) { bar.setProgress(Math.max(0.0, Math.min(1.0, (double) progress))); }
        @Override public @NotNull BossBarColor getColor() { return color; }
        @Override public void setColor(@NotNull BossBarColor color) { this.color = color == null ? BossBarColor.WHITE : color; bar.setColor(toColor(this.color)); }
        @Override public @NotNull BossBarStyle getStyle() { return style; }
        @Override public void setStyle(@NotNull BossBarStyle style) { this.style = style == null ? BossBarStyle.SOLID : style; bar.setStyle(toStyle(this.style)); }
        @Override public void addViewer(@NotNull PlayerAudience player) { Player p = playerHandle(player); runOnPlayer(p, () -> bar.addPlayer(p)); viewers.add(player); }
        @Override public void removeViewer(@NotNull PlayerAudience player) { Player p = playerHandle(player); runOnPlayer(p, () -> bar.removePlayer(p)); viewers.remove(player); }
        @Override public @NotNull Collection<PlayerAudience> viewers() { return new ArrayList<PlayerAudience>(viewers); }
        @Override public void clearViewers() {
            for (PlayerAudience v : new ArrayList<PlayerAudience>(viewers)) {
                Object h = v.handle();
                if (h instanceof Player) runOnPlayer((Player) h, () -> bar.removePlayer((Player) h));
            }
            viewers.clear();
        }
        @Override public void remove() { clearViewers(); bar.setVisible(false); }
    }
}
