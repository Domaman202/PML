package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandSender;

final class FabricCommandSender implements CommandSender {

    private final CommandSourceStack source;

    FabricCommandSender(CommandSourceStack source) {
        this.source = source;
    }

    FabricCommandSender(Object source) {
        this((CommandSourceStack) source);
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
    public boolean hasPermission(@Nullable String permission) {
        if (permission == null || permission.trim().isEmpty()) return true;
        try {
            // Optional integration: Lucko Fabric Permissions API (fabric-permissions-api-v0), if present.
            Boolean ext = checkFabricPermissionsApi(permission);
            if (ext != null) return ext;

            if (isConsole() || source.getEntity() == null) return true;
            // String permission nodes -> MC permission levels (MC 26.1.2 permission API).
            String p = permission.trim().toLowerCase(java.util.Locale.ROOT);
            int level = (p.endsWith(".reload") || p.contains("reload") || p.endsWith(".admin")) ? 2 : 0;
            PermissionLevel permLevel = PermissionLevel.byId(level);
            return source.permissions().hasPermission(new Permission.HasCommandLevel(permLevel));
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Optional Lucko Fabric Permissions API integration.
     * Returns null when API is unavailable or does not provide a definitive result.
     */
    private @Nullable Boolean checkFabricPermissionsApi(@NotNull String permission) {
        try {
            Class<?> perms = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            // Try: check(CommandSource, String, int) -> boolean
            try {
                java.lang.reflect.Method m = perms.getMethod("check", net.minecraft.commands.CommandSourceStack.class, String.class, int.class);
                Object r = m.invoke(null, source, permission, defaultVanillaLevel(permission));
                if (r instanceof Boolean) return (Boolean) r;
            } catch (NoSuchMethodException ignored) {
                // try alternative signature below
            }
            // Try: check(CommandSource, String) -> TriState/boolean-like
            try {
                java.lang.reflect.Method m = perms.getMethod("getPermissionValue", net.minecraft.commands.CommandSourceStack.class, String.class);
                Object tri = m.invoke(null, source, permission);
                if (tri != null) {
                    String name = String.valueOf(tri);
                    if ("TRUE".equals(name)) return Boolean.TRUE;
                    if ("FALSE".equals(name)) return Boolean.FALSE;
                    // DEFAULT -> fall back to vanilla
                    return null;
                }
            } catch (NoSuchMethodException ignored) {
                // no-op
            }
        } catch (ClassNotFoundException ignored) {
            // API not installed
        } catch (Throwable ignored) {
            // Fall back to vanilla
        }
        return null;
    }

    private static int defaultVanillaLevel(@NotNull String permission) {
        String p = permission.trim().toLowerCase(java.util.Locale.ROOT);
        return (p.endsWith(".reload") || p.contains("reload") || p.endsWith(".admin")) ? 2 : 0;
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
    public @Nullable Object nativeHandle() {
        return source;
    }
}
