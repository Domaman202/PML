package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.text.v1.Text;
import ru.pml.core.server.v1.AbstractServerService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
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
        };
    }
}
