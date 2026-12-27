package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.api.text.v1.Text;

final class FabricCommandSender implements CommandSender {

    private final CommandSourceStack source;
    private final PermissionService permissions;

    FabricCommandSender(CommandSourceStack source, PermissionService permissions) {
        this.source = source;
        this.permissions = permissions;
    }

    FabricCommandSender(Object source, PermissionService permissions) {
        this((CommandSourceStack) source, permissions);
    }

    FabricCommandSender(CommandSourceStack source) {
        this(source, null);
    }

    FabricCommandSender(Object source) {
        this((CommandSourceStack) source, null);
    }

    @Override
    public @NotNull String name() {
        try {
            String name = source.getTextName();
            return name == null ? "unknown" : name;
        } catch (Throwable t) {
            return "unknown";
        }
    }

    @Override
    public void sendMessage(@NotNull String message) {
        String msg = message == null ? "" : message;
        try {
            source.sendSystemMessage(Component.literal(msg));
        } catch (Throwable t) {
            System.out.println(msg);
        }
    }

    @Override
    public void sendMessage(@NotNull Text message) {
        try {
            source.sendSystemMessage(FabricTexts.toMinecraft(message == null ? Text.empty() : message));
        } catch (Throwable t) {
            sendMessage(message == null ? "" : message.toPlain());
        }
    }

    @Override
    public boolean hasPermission(@Nullable String permission) {
        if (permission == null || permission.trim().isEmpty()) return true;
        try {
            if (isConsole() || source.getEntity() == null) return true;
            String p = permission.trim();
            PermissionDefault def = defaultForNode(p);
            PermissionService svc = this.permissions;
            if (svc != null) {
                return svc.check(this, p, def);
            }
            // Fallback: vanilla MC permission level.
            int level = (def == PermissionDefault.OP) ? 2 : 0;
            return source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(level)));
        } catch (Throwable t) {
            return false;
        }
    }

    private static PermissionDefault defaultForNode(@NotNull String permission) {
        String p = permission.trim().toLowerCase(java.util.Locale.ROOT);
        if (p.endsWith(".reload") || p.contains("reload") || p.endsWith(".admin")) {
            return PermissionDefault.OP;
        }
        return PermissionDefault.TRUE;
    }

    @Override
    public boolean isConsole() {
        try {
            return source.getEntity() == null;
        } catch (Throwable t) {
            return true;
        }
    }

    @Override
    public @Nullable java.util.UUID uniqueId() {
        try {
            var e = source.getEntity();
            return e == null ? null : e.getUUID();
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public @Nullable Object nativeHandle() {
        return source;
    }
}
