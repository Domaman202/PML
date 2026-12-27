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
            // Console / command blocks / server-side no-entity sources.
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
