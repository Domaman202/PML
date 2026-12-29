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

    private PlayerAudience wrap(final ServerPlayer p) {
        return new PlayerAudience() {
            @Override public @NotNull UUID uniqueId() { return p.getUUID(); }
            @Override public void sendMessage(String message) { p.sendSystemMessage(Component.literal(message == null ? "" : message)); }
            @Override public void sendMessage(Text message) { p.sendSystemMessage(FabricTexts.toMinecraft(message == null ? Text.empty() : message)); }
            @Override public @NotNull String name() { return p.getGameProfile().name(); }
            @Override public Object handle() { return p; }

            @Override
            public void sendActionBar(@NotNull Text message) {
                try {
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(FabricTexts.toMinecraft(message == null ? Text.empty() : message)));
                } catch (Throwable t) {
                    PlayerAudience.super.sendActionBar(message);
                }
            }

            @Override
            public void sendTitle(@NotNull Text title, @NotNull Text subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
                try {
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(Math.max(0, fadeInTicks), Math.max(0, stayTicks), Math.max(0, fadeOutTicks)));
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(FabricTexts.toMinecraft(title == null ? Text.empty() : title)));
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(FabricTexts.toMinecraft(subtitle == null ? Text.empty() : subtitle)));
                } catch (Throwable t) {
                    PlayerAudience.super.sendTitle(title, subtitle, fadeInTicks, stayTicks, fadeOutTicks);
                }
            }

            @Override
            public void clearTitle() {
                try {
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundClearTitlesPacket(false));
                } catch (Throwable ignored) { }
            }

            @Override
            public void kick(@NotNull Text reason) {
                try {
                    p.connection.disconnect(FabricTexts.toMinecraft(reason == null ? Text.empty() : reason));
                } catch (Throwable ignored) { }
            }

            @Override
            public void playSound(@NotNull String key, float volume, float pitch) {
                try {
                    net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.parse(key);
                    net.minecraft.sounds.SoundEvent ev = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id);
                    p.playSound(ev, volume, pitch);
                } catch (Throwable ignored) { }
            }

            @Override
            public @NotNull java.util.Optional<ru.pml.api.server.v1.Position> position() {
                try {
                    net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) p.level();
                    String world = String.valueOf(level.dimension().identifier());
                    return java.util.Optional.of(new ru.pml.api.server.v1.Position(world, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
                } catch (Throwable t) {
                    return java.util.Optional.empty();
                }
            }

            @Override
            public @NotNull java.util.Optional<String> worldName() {
                try {
                    net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) p.level();
                    return java.util.Optional.of(String.valueOf(level.dimension().identifier()));
                } catch (Throwable t) {
                    return java.util.Optional.empty();
                }
            }

            @Override
            public boolean teleport(@NotNull ru.pml.api.server.v1.Position position) {
                try {
                    if (position == null) return false;
                    MinecraftServer srv = p.level().getServer();
                    if (srv == null) return false;
                    net.minecraft.server.level.ServerLevel target = null;
                    for (net.minecraft.server.level.ServerLevel level : srv.getAllLevels()) {
                        if (String.valueOf(level.dimension().identifier()).equals(position.world())) {
                            target = level;
                            break;
                        }
                    }
                    if (target == null) return false;
                    final net.minecraft.server.level.ServerLevel to = target;
                    // Reflective to survive mapping/signature differences across MC versions.
                    for (java.lang.reflect.Method m : p.getClass().getMethods()) {
                        if (!"teleportTo".equals(m.getName())) continue;
                        Class<?>[] pt = m.getParameterTypes();
                        try {
                            if (pt.length == 8) {
                                // (ServerLevel, double,double,double, Set, float,float, boolean)
                                m.invoke(p, to, position.x(), position.y(), position.z(), java.util.Collections.emptySet(), position.yaw(), position.pitch(), Boolean.FALSE);
                                return true;
                            }
                            if (pt.length == 6) {
                                // (ServerLevel, double,double,double, float,float)
                                m.invoke(p, to, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
                                return true;
                            }
                        } catch (Throwable ignored) {}
                    }
                    // Last resort: moveTo + connection sync (reflective for mapping safety)
                    try {
                        java.lang.reflect.Method m = p.getClass().getMethod("moveTo", double.class, double.class, double.class, float.class, float.class);
                        m.invoke(p, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
                        return true;
                    } catch (Throwable ignored) {}
                    return false;
                } catch (Throwable t) {
                    return false;
                }
            }

            @Override
            public void closeInventory() {
                try { p.closeContainer(); } catch (Throwable ignored) { }
            }

            @Override
            public boolean isOperator() {
                try {
                    MinecraftServer srv = server.get();
                    if (srv == null) return false;
                    return srv.getPlayerList().isOp(new net.minecraft.server.players.NameAndId(p.getUUID(), p.getGameProfile().name()));
                } catch (Throwable t) {
                    return false;
                }
            }

            @Override
            public void setOperator(boolean value) {
                try {
                    MinecraftServer srv = server.get();
                    if (srv == null) return;
                    net.minecraft.server.players.NameAndId id = new net.minecraft.server.players.NameAndId(p.getUUID(), p.getGameProfile().name());
                    if (value) srv.getPlayerList().op(id); else srv.getPlayerList().deop(id);
                    srv.getPlayerList().sendPlayerPermissionLevel(p);
                } catch (Throwable ignored) { }
            }
        };
    }
}
