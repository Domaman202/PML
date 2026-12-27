package ru.pml.adapter.loader.fabric.mc_26_1_2;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.core.permission.v1.PermissionRegistry;

final class FabricPermissionService implements PermissionService {

    private final PermissionRegistry registry = new PermissionRegistry();

    @Override
    public boolean check(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (subject == null) throw new IllegalArgumentException("subject must not be null");
        if (node == null || node.trim().isEmpty()) throw new IllegalArgumentException("node must not be empty");
        if (defaultValue == null) throw new IllegalArgumentException("defaultValue must not be null");

        CommandSourceStack source = asCommandSource(subject);
        if (source != null) {
            return checkSource(source, node.trim(), defaultValue);
        }

        Entity entity = asEntity(subject);
        if (entity != null) {
            return checkEntity(entity, node.trim(), defaultValue);
        }

        // Unknown subject: static fallback only.
        return defaultValue == PermissionDefault.TRUE || defaultValue == PermissionDefault.NOT_OP;
    }

    private static boolean checkSource(CommandSourceStack source, String node, PermissionDefault def) {
        TriState tri = Permissions.getPermissionValue(source, node);
        if (tri == TriState.TRUE) return true;
        if (tri == TriState.FALSE) return false;
        switch (def) {
            case TRUE:
                return true;
            case FALSE:
                return false;
            case NOT_OP:
                return !Permissions.check(source, node, PermissionLevel.GAMEMASTERS);
            case OP:
            default:
                return Permissions.check(source, node, PermissionLevel.GAMEMASTERS);
        }
    }

    private static boolean checkEntity(Entity entity, String node, PermissionDefault def) {
        TriState tri = Permissions.getPermissionValue(entity, node);
        if (tri == TriState.TRUE) return true;
        if (tri == TriState.FALSE) return false;
        switch (def) {
            case TRUE:
                return true;
            case FALSE:
                return false;
            case NOT_OP:
                return !Permissions.check(entity, node, PermissionLevel.GAMEMASTERS);
            case OP:
            default:
                return Permissions.check(entity, node, PermissionLevel.GAMEMASTERS);
        }
    }

    private static CommandSourceStack asCommandSource(Object subject) {
        if (subject instanceof CommandSourceStack) return (CommandSourceStack) subject;
        if (subject instanceof ru.pml.api.command.v1.CommandSender) {
            Object nativeHandle = ((ru.pml.api.command.v1.CommandSender) subject).nativeHandle();
            if (nativeHandle instanceof CommandSourceStack) return (CommandSourceStack) nativeHandle;
        }
        return null;
    }

    private static Entity asEntity(Object subject) {
        if (subject instanceof Entity) return (Entity) subject;
        if (subject instanceof ru.pml.api.command.v1.CommandSender) {
            Object nativeHandle = ((ru.pml.api.command.v1.CommandSender) subject).nativeHandle();
            if (nativeHandle instanceof Entity) return (Entity) nativeHandle;
        }
        return null;
    }

    @Override
    public void register(@NotNull PermissionNode node) {
        registry.register(node);
    }

    @Override
    public @NotNull java.util.Collection<PermissionNode> nodes() {
        return registry.nodes();
    }

    @Override
    public @NotNull String resolveInfo(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        PermissionDecision d = resolve(subject, node, defaultValue);
        return (d.allowed() ? "allowed" : "denied") + " (" + d.source() + ", default=" + d.defaultValue() + ")";
    }

    @Override
    public @NotNull ru.pml.api.permission.v1.PermissionDecision resolve(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (subject == null || node == null || node.trim().isEmpty() || defaultValue == null) {
            return new ru.pml.api.permission.v1.PermissionDecision(false, "invalid", defaultValue == null ? PermissionDefault.FALSE : defaultValue, node == null ? "unknown" : node);
        }
        String n = node.trim();
        CommandSourceStack source = asCommandSource(subject);
        if (source != null) {
            TriState tri = Permissions.getPermissionValue(source, n);
            if (tri != TriState.DEFAULT) {
                return new ru.pml.api.permission.v1.PermissionDecision(tri == TriState.TRUE, "fabric-permissions-api", defaultValue, n);
            }
            boolean allowed = checkSource(source, n, defaultValue);
            return new ru.pml.api.permission.v1.PermissionDecision(allowed, "vanilla", defaultValue, n);
        }
        Entity entity = asEntity(subject);
        if (entity != null) {
            TriState tri = Permissions.getPermissionValue(entity, n);
            if (tri != TriState.DEFAULT) {
                return new ru.pml.api.permission.v1.PermissionDecision(tri == TriState.TRUE, "fabric-permissions-api", defaultValue, n);
            }
            boolean allowed = checkEntity(entity, n, defaultValue);
            return new ru.pml.api.permission.v1.PermissionDecision(allowed, "vanilla", defaultValue, n);
        }
        boolean allowed = defaultValue == PermissionDefault.TRUE || defaultValue == PermissionDefault.NOT_OP;
        return new ru.pml.api.permission.v1.PermissionDecision(allowed, "default", defaultValue, n);
    }
}
