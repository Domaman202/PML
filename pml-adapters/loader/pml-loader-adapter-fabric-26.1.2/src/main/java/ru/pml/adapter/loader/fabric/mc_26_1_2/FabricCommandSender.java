package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.api.text.v1.Text;
import java.util.Locale;
import java.util.UUID;

final class FabricCommandSender implements CommandSender {

    private final Object source;
    private final PermissionService permissions;

    FabricCommandSender(CommandSourceStack source, PermissionService permissions) {
        this.source = source;
        this.permissions = permissions;
    }

    FabricCommandSender(FabricClientCommandSource source, PermissionService permissions) {
        this.source = source;
        this.permissions = permissions;
    }

    FabricCommandSender(Object source, PermissionService permissions) {
        this.source = source;
        this.permissions = permissions;
    }

    FabricCommandSender(CommandSourceStack source) {
        this(source, null);
    }

    FabricCommandSender(Object source) {
        this((Object) source, (PermissionService) null);
    }

    @Override
    public @NotNull String name() {
        if (source instanceof CommandSourceStack) {
            String name = ((CommandSourceStack) source).getTextName();
            return name == null ? "unknown" : name;
        }
        if (source instanceof FabricClientCommandSource) {
            FabricClientCommandSource cs = (FabricClientCommandSource) source;
            if (cs.getPlayer() != null && cs.getPlayer().getGameProfile() != null) {
                String n = cs.getPlayer().getGameProfile().name();
                if (n != null && !n.isEmpty()) return n;
            }
            if (cs.getClient() != null && cs.getClient().getUser() != null) {
                String n = cs.getClient().getUser().getName();
                if (n != null && !n.isEmpty()) return n;
            }
            return "client";
        }
        return "unknown";
    }

    @Override
    public void sendMessage(@NotNull String message) {
        String msg = message == null ? "" : message;
        if (source instanceof CommandSourceStack) {
            ((CommandSourceStack) source).sendSystemMessage(Component.literal(msg));
            return;
        }
        if (source instanceof FabricClientCommandSource) {
            ((FabricClientCommandSource) source).sendFeedback(Component.literal(msg));
            return;
        }
        ru.pml.loader.api.Logger.get("PML").info(msg);
    }

    @Override
    public void sendMessage(@NotNull Text message) {
        Component c = FabricTexts.toMinecraft(message == null ? Text.empty() : message);
        if (source instanceof CommandSourceStack) {
            ((CommandSourceStack) source).sendSystemMessage(c);
            return;
        }
        if (source instanceof FabricClientCommandSource) {
            ((FabricClientCommandSource) source).sendFeedback(c);
            return;
        }
        sendMessage(message == null ? "" : message.toPlain());
    }

    @Override
    public boolean hasPermission(@Nullable String permission) {
        if (permission == null || permission.trim().isEmpty()) return true;
        return hasPermission(permission, defaultForNode(permission.trim()));
    }

    @Override
    public boolean hasPermission(@Nullable String permission, @NotNull PermissionDefault def) {
        if (permission == null || permission.trim().isEmpty()) return true;
        PermissionDefault effectiveDef = def == null ? defaultForNode(permission.trim()) : def;
        if (isConsole() || isClientSource()) {
            PermissionService svc = this.permissions;
            if (svc != null) return svc.check(this, permission.trim(), effectiveDef);
            return effectiveDef == PermissionDefault.TRUE || effectiveDef == PermissionDefault.NOT_OP;
        }
        String p = permission.trim();
        PermissionService svc = this.permissions;
        if (svc != null) return svc.check(this, p, effectiveDef);
        CommandSourceStack ss = (CommandSourceStack) source;
        switch (effectiveDef) {
            case TRUE:
                return true;
            case FALSE:
                return false;
            case NOT_OP:
                return !ss.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS));
            case OP:
            default:
                return ss.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS));
        }
    }

    private boolean isClientSource() {
        return source instanceof FabricClientCommandSource;
    }

    private static PermissionDefault defaultForNode(@NotNull String permission) {
        String p = permission.trim().toLowerCase(Locale.ROOT);
        if (p.endsWith(".reload") || p.contains("reload") || p.endsWith(".admin")) {
            return PermissionDefault.OP;
        }
        return PermissionDefault.TRUE;
    }

    @Override
    public boolean isConsole() {
        if (source instanceof CommandSourceStack) {
            return ((CommandSourceStack) source).getEntity() == null;
        }
        if (source instanceof FabricClientCommandSource) return false;
        return true;
    }

    @Override
    public @Nullable UUID uniqueId() {
        if (source instanceof CommandSourceStack) {
            var e = ((CommandSourceStack) source).getEntity();
            return e == null ? null : e.getUUID();
        }
        if (source instanceof FabricClientCommandSource) {
            FabricClientCommandSource cs = (FabricClientCommandSource) source;
            if (cs.getPlayer() != null) return cs.getPlayer().getUUID();
            if (cs.getClient() != null && cs.getClient().getUser() != null) {
                return cs.getClient().getUser().getProfileId();
            }
        }
        return null;
    }

    @Override
    public @Nullable Object nativeHandle() {
        return source;
    }
}
