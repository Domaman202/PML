package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.display.v1.BossBar;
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
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;

final class FabricDisplayService implements DisplayService {
    @Override
    public @NotNull BossBar createBossBar(@NotNull Text title, @NotNull BossBarColor color, @NotNull BossBarStyle style) {
        return new PmlBossBar(title, color, style);
    }

    @Override
    public void setTabList(@NotNull PlayerAudience player, @NotNull Text header, @NotNull Text footer) {
        ServerPlayer p = player(player);
        p.connection.send(new ClientboundTabListPacket(
                FabricTexts.toMinecraft(header == null ? Text.empty() : header),
                FabricTexts.toMinecraft(footer == null ? Text.empty() : footer)
        ));
    }

    @Override
    public void setSidebar(@NotNull PlayerAudience player, @NotNull Sidebar sidebar) {
        ServerPlayer p = player(player);
        try {
            // Remove previous objective first to avoid "objective already exists" on client.
            net.minecraft.world.scores.Scoreboard sbRemove = new net.minecraft.world.scores.Scoreboard();
            net.minecraft.world.scores.Objective old = sbRemove.addObjective(
                    "pmlsb",
                    net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,
                    net.minecraft.network.chat.Component.empty(),
                    net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER,
                    true,
                    null
            );
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetObjectivePacket(old, 1));

            net.minecraft.world.scores.Scoreboard sb = new net.minecraft.world.scores.Scoreboard();
            net.minecraft.world.scores.Objective obj = sb.addObjective(
                    "pmlsb",
                    net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,
                    FabricTexts.toMinecraft(sidebar.title() == null ? Text.empty() : sidebar.title()),
                    net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER,
                    true,
                    null
            );
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetObjectivePacket(obj, 0));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket(net.minecraft.world.scores.DisplaySlot.SIDEBAR, obj));

            int score = sidebar.lines().size();
            Set<String> used = new HashSet<String>();
            for (Text line : sidebar.lines()) {
                String entry = line == null ? "" : line.toPlain();
                if (entry.length() > 40) entry = entry.substring(0, 40);
                if (entry.isEmpty()) entry = " ";
                while (!used.add(entry)) entry = entry + "§r";
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetScorePacket(
                        entry,
                        "pmlsb",
                        score--,
                        Optional.of(FabricTexts.toMinecraft(line == null ? Text.empty() : line)),
                        Optional.empty()
                ));
            }
        } catch (Throwable t) {
            // Fallback to safe visible output instead of breaking command flow.
            p.sendSystemMessage(FabricTexts.toMinecraft(sidebar.title() == null ? Text.empty() : sidebar.title()));
            for (Text line : sidebar.lines()) {
                p.sendSystemMessage(FabricTexts.toMinecraft(line == null ? Text.empty() : line));
            }
        }
    }

    @Override
    public void removeSidebar(@NotNull PlayerAudience player) {
        ServerPlayer p = player(player);
        try {
            net.minecraft.world.scores.Scoreboard sb = new net.minecraft.world.scores.Scoreboard();
            net.minecraft.world.scores.Objective obj = sb.addObjective(
                    "pmlsb",
                    net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,
                    net.minecraft.network.chat.Component.empty(),
                    net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER,
                    true,
                    null
            );
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetObjectivePacket(obj, 1));
        } catch (Throwable ignored) {
        }
    }

    private static ServerPlayer player(PlayerAudience player) {
        Object h = player.handle();
        if (h instanceof ServerPlayer) return (ServerPlayer) h;
        throw new IllegalArgumentException("Fabric PlayerAudience handle is not a ServerPlayer");
    }

    private static final class PmlBossBar implements BossBar {
        private final ServerBossEvent bar;
        private final Set<PlayerAudience> viewers = new LinkedHashSet<PlayerAudience>();
        private volatile Text title;
        private volatile boolean removed;

        PmlBossBar(Text title, BossBarColor color, BossBarStyle style) {
            this.title = title == null ? Text.empty() : title;
            this.bar = new ServerBossEvent(
                    UUID.randomUUID(),
                    FabricTexts.toMinecraft(this.title),
                    toColor(color),
                    toOverlay(style)
            );
        }

        @Override public @NotNull Text getTitle() { return title; }
        @Override public void setTitle(@NotNull Text title) { this.title = title == null ? Text.empty() : title; bar.setName(FabricTexts.toMinecraft(this.title)); }
        @Override public float getProgress() { return bar.getProgress(); }
        @Override public void setProgress(float progress) { bar.setProgress(Math.max(0.0f, Math.min(1.0f, progress))); }
        @Override public @NotNull BossBarColor getColor() { return fromColor(bar.getColor()); }
        @Override public void setColor(@NotNull BossBarColor color) { bar.setColor(toColor(color)); }
        @Override public @NotNull BossBarStyle getStyle() { return fromOverlay(bar.getOverlay()); }
        @Override public void setStyle(@NotNull BossBarStyle style) { bar.setOverlay(toOverlay(style)); }

        @Override
        public void addViewer(@NotNull PlayerAudience player) {
            if (removed) return;
            ServerPlayer p = FabricDisplayService.player(player);
            bar.addPlayer(p);
            viewers.add(player);
        }

        @Override
        public void removeViewer(@NotNull PlayerAudience player) {
            ServerPlayer p = FabricDisplayService.player(player);
            bar.removePlayer(p);
            viewers.remove(player);
        }

        @Override
        public @NotNull Collection<PlayerAudience> viewers() { return new ArrayList<PlayerAudience>(viewers); }

        @Override
        public void clearViewers() {
            for (PlayerAudience v : new ArrayList<PlayerAudience>(viewers)) {
                try { removeViewer(v); } catch (Throwable ignored) {}
            }
            viewers.clear();
        }

        @Override
        public void remove() {
            removed = true;
            clearViewers();
            bar.setVisible(false);
        }

        private static BossEvent.BossBarColor toColor(BossBarColor c) {
            if (c == null) return BossEvent.BossBarColor.WHITE;
            switch (c) {
                case PINK: return BossEvent.BossBarColor.PINK;
                case BLUE: return BossEvent.BossBarColor.BLUE;
                case RED: return BossEvent.BossBarColor.RED;
                case GREEN: return BossEvent.BossBarColor.GREEN;
                case YELLOW: return BossEvent.BossBarColor.YELLOW;
                case PURPLE: return BossEvent.BossBarColor.PURPLE;
                case WHITE:
                default: return BossEvent.BossBarColor.WHITE;
            }
        }
        private static BossBarColor fromColor(BossEvent.BossBarColor c) {
            if (c == null) return BossBarColor.WHITE;
            try { return BossBarColor.valueOf(c.name()); } catch (Exception e) { return BossBarColor.WHITE; }
        }
        private static BossEvent.BossBarOverlay toOverlay(BossBarStyle s) {
            if (s == null) return BossEvent.BossBarOverlay.PROGRESS;
            switch (s) {
                case SEGMENTED_6: return BossEvent.BossBarOverlay.NOTCHED_6;
                case SEGMENTED_10: return BossEvent.BossBarOverlay.NOTCHED_10;
                case SEGMENTED_12: return BossEvent.BossBarOverlay.NOTCHED_12;
                case SEGMENTED_20: return BossEvent.BossBarOverlay.NOTCHED_20;
                case SOLID:
                default: return BossEvent.BossBarOverlay.PROGRESS;
            }
        }
        private static BossBarStyle fromOverlay(BossEvent.BossBarOverlay o) {
            if (o == null) return BossBarStyle.SOLID;
            switch (o) {
                case NOTCHED_6: return BossBarStyle.SEGMENTED_6;
                case NOTCHED_10: return BossBarStyle.SEGMENTED_10;
                case NOTCHED_12: return BossBarStyle.SEGMENTED_12;
                case NOTCHED_20: return BossBarStyle.SEGMENTED_20;
                case PROGRESS:
                default: return BossBarStyle.SOLID;
            }
        }
    }
}
