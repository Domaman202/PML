package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;
import ru.pml.core.server.v1.AbstractServerService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

final class FoliaServerService extends AbstractServerService {

    private final Audience console = new Audience() {
        @Override public void sendMessage(String message) { Bukkit.getConsoleSender().sendMessage(message == null ? "" : message); }
        @Override public void sendMessage(Text message) {
            // Совместимость с серверами без Adventure API у консоли.
            try { Bukkit.getConsoleSender().sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); }
            catch (LinkageError | IllegalStateException t) { sendMessage(message == null ? "" : message.toPlain()); }
        }
        @Override public @NotNull String name() { return "console"; }
        @Override public Object handle() { return Bukkit.getConsoleSender(); }
    };

    @Override
    public @NotNull Audience console() {
        return console;
    }

    @Override
    public @NotNull Collection<? extends PlayerAudience> onlinePlayers() {
        List<PlayerAudience> out = new ArrayList<PlayerAudience>();
        for (Player p : Bukkit.getOnlinePlayers()) out.add(FoliaPlayer.wrap(p));
        return out;
    }
}
