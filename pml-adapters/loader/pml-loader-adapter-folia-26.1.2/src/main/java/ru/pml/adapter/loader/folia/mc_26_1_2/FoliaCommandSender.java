package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.api.text.v1.Text;
import java.util.Locale;
import java.util.UUID;

final class FoliaCommandSender implements ru.pml.api.command.v1.CommandSender {

    private final CommandSender handle;
    private final PermissionService permissions;

    FoliaCommandSender(@NotNull CommandSender handle, @Nullable PermissionService permissions) {
        this.handle = handle;
        this.permissions = permissions;
    }

    FoliaCommandSender(@NotNull CommandSender handle) {
        this(handle, null);
    }

    @Override
    public @NotNull String name() {
        try {
            String n = handle.getName();
            return n == null ? "unknown" : n;
        } catch (Throwable t) {
            return "unknown";
        }
    }

    @Override
    public void sendMessage(@NotNull String message) {
        try {
            handle.sendMessage(message == null ? "" : message);
        } catch (Throwable ignored) {
            // no-op
        }
    }

    @Override
    public void sendMessage(@NotNull Text message) {
        try {
            handle.sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message));
        } catch (Throwable t) {
            try {
                handle.sendMessage(message == null ? "" : message.toPlain());
            } catch (Throwable ignored) {
            }
        }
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
        try {
            PermissionService svc = this.permissions;
            if (svc != null) {
                return svc.check(this, permission.trim(), effectiveDef);
            }
            // No PML permission service: respect Bukkit explicit permission, else declared default.
            if (handle.isPermissionSet(permission) || handle.getServer().getPluginManager().getPermission(permission) != null) {
                return handle.hasPermission(permission);
            }
            switch (effectiveDef) {
                case TRUE: return true;
                case FALSE: return false;
                case NOT_OP: return !handle.isOp();
                case OP:
                default: return handle.isOp();
            }
        } catch (Throwable t) {
            return effectiveDef == PermissionDefault.TRUE || effectiveDef == PermissionDefault.NOT_OP;
        }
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
        return handle instanceof ConsoleCommandSender;
    }

    @Override
    public @Nullable UUID uniqueId() {
        try {
            if (handle instanceof org.bukkit.entity.Player) return ((org.bukkit.entity.Player) handle).getUniqueId();
        } catch (Throwable ignored) {}
        return null;
    }

    @Override
    public @Nullable Object nativeHandle() {
        return handle;
    }
}
