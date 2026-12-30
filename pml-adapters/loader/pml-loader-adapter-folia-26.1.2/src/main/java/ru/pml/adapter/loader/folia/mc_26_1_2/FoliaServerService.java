package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.text.v1.Text;
import ru.pml.core.server.v1.AbstractServerService;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class FoliaServerService extends AbstractServerService {
    @Override
    public @NotNull Audience console() {
        return wrap(Bukkit.getConsoleSender(), "console");
    }

    @Override
    public @NotNull Collection<? extends PlayerAudience> onlinePlayers() {
        List<PlayerAudience> out = new ArrayList<PlayerAudience>();
        for (Player p : Bukkit.getOnlinePlayers()) out.add(wrapPlayer(p));
        return out;
    }

    private static Audience wrap(final org.bukkit.command.CommandSender sender, final String name) {
        return new Audience() {
            @Override public void sendMessage(String message) { sender.sendMessage(message == null ? "" : message); }
            @Override public void sendMessage(Text message) { try { sender.sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); } catch (Throwable t) { sendMessage(message == null ? "" : message.toPlain()); } }
            @Override public @NotNull String name() { return name; }
            @Override public Object handle() { return sender; }
        };
    }

    private static PlayerAudience wrapPlayer(final Player p) {
        return new PlayerAudience() {
            @Override public @NotNull UUID uniqueId() { return p.getUniqueId(); }
            @Override public void sendMessage(String message) { p.sendMessage(message == null ? "" : message); }
            @Override public void sendMessage(Text message) { try { p.sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); } catch (Throwable t) { sendMessage(message == null ? "" : message.toPlain()); } }
            @Override public @NotNull String name() { return p.getName(); }
            @Override public Object handle() { return p; }

            @Override
            public void sendActionBar(@NotNull Text message) {
                try { p.sendActionBar(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); }
                catch (Throwable t) { PlayerAudience.super.sendActionBar(message); }
            }

            @Override
            public void sendTitle(@NotNull Text title, @NotNull Text subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
                try {
                    net.kyori.adventure.title.Title.Times times = net.kyori.adventure.title.Title.Times.times(
                            Duration.ofMillis(Math.max(0, fadeInTicks) * 50L),
                            Duration.ofMillis(Math.max(0, stayTicks) * 50L),
                            Duration.ofMillis(Math.max(0, fadeOutTicks) * 50L));
                    p.showTitle(net.kyori.adventure.title.Title.title(
                            FoliaTexts.toAdventure(title == null ? Text.empty() : title),
                            FoliaTexts.toAdventure(subtitle == null ? Text.empty() : subtitle),
                            times));
                } catch (Throwable t) {
                    PlayerAudience.super.sendTitle(title, subtitle, fadeInTicks, stayTicks, fadeOutTicks);
                }
            }

            @Override
            public void clearTitle() {
                try { p.clearTitle(); } catch (Throwable ignored) { }
            }

            @Override
            public void kick(@NotNull Text reason) {
                try { p.kick(FoliaTexts.toAdventure(reason == null ? Text.empty() : reason)); }
                catch (Throwable ignored) { }
            }

            @Override
            public void playSound(@NotNull Identifier key, float volume, float pitch) {
                try {
                    net.kyori.adventure.key.Key k = net.kyori.adventure.key.Key.key(key.toString());
                    p.playSound(net.kyori.adventure.sound.Sound.sound(k, net.kyori.adventure.sound.Sound.Source.MASTER, volume, pitch));
                } catch (Throwable ignored) { }
            }

            @Override
            public @NotNull Optional<Position> position() {
                try {
                    Location l = p.getLocation();
                    if (l == null || l.getWorld() == null) return Optional.empty();
                    return Optional.of(new Position(Identifier.of(l.getWorld().getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
                } catch (Throwable t) {
                    return Optional.empty();
                }
            }

            @Override
            public @NotNull Optional<Identifier> worldName() {
                try { return p.getWorld() == null ? Optional.empty() : Optional.of(Identifier.of(p.getWorld().getName())); }
                catch (Throwable t) { return Optional.empty(); }
            }

            @Override
            public boolean teleport(@NotNull ru.pml.api.server.v1.Position position) {
                try {
                    if (position == null) return false;
                    World w = Bukkit.getWorld(position.world().toString());
                    if (w == null) w = Bukkit.getWorld(position.world().path());
                    if (w == null) return false;
                    Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
                    // Folia-safe teleport
                    try {
                        p.teleportAsync(loc);
                        return true;
                    } catch (Throwable noAsync) {
                        p.teleport(loc);
                        return true;
                    }
                } catch (Throwable t) {
                    return false;
                }
            }

            @Override
            public void closeInventory() {
                try { p.closeInventory(); } catch (Throwable ignored) { }
            }

            @Override
            public boolean isOperator() {
                try { return p.isOp(); } catch (Throwable t) { return false; }
            }

            @Override
            public void setOperator(boolean value) {
                try { p.setOp(value); } catch (Throwable ignored) { }
            }
        };
    }
}
