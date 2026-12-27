package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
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
import java.util.function.Supplier;

final class FabricServerService extends AbstractServerService {
    private final Supplier<MinecraftServer> server;

    FabricServerService(Supplier<MinecraftServer> server) { this.server = server; }

    @Override
    public @NotNull Audience console() {
        return new Audience() {
            @Override public void sendMessage(String message) {
                MinecraftServer s = server.get(); if (s == null) return;
                s.sendSystemMessage(Component.literal(message == null ? "" : message));
            }
            @Override public void sendMessage(Text message) {
                MinecraftServer s = server.get(); if (s == null) return;
                s.sendSystemMessage(FabricTexts.toMinecraft(message == null ? Text.empty() : message));
            }
            @Override public @NotNull String name() { return "console"; }
            @Override public Object handle() { return server.get(); }
        };
    }

    @Override
    public @NotNull Collection<? extends PlayerAudience> onlinePlayers() {
        List<PlayerAudience> out = new ArrayList<PlayerAudience>();
        MinecraftServer s = server.get();
        if (s == null) return out;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) out.add(wrap(p));
        return out;
    }

    private static PlayerAudience wrap(final ServerPlayer p) {
        return new PlayerAudience() {
            @Override public @NotNull UUID uniqueId() { return p.getUUID(); }
            @Override public void sendMessage(String message) { p.sendSystemMessage(Component.literal(message == null ? "" : message)); }
            @Override public void sendMessage(Text message) { p.sendSystemMessage(FabricTexts.toMinecraft(message == null ? Text.empty() : message)); }
            @Override public @NotNull String name() { return p.getGameProfile().name(); }
            @Override public Object handle() { return p; }
        };
    }
}
