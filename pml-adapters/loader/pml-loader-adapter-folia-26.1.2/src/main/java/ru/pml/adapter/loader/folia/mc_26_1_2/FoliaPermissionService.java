package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.core.permission.v1.PermissionRegistry;

final class FoliaPermissionService implements PermissionService {

    private final PermissionRegistry registry = new PermissionRegistry();

    @Override
    public boolean check(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (subject == null) throw new IllegalArgumentException("subject must not be null");
        if (node == null || node.trim().isEmpty()) throw new IllegalArgumentException("node must not be empty");
        if (defaultValue == null) throw new IllegalArgumentException("defaultValue must not be null");

        CommandSender sender = asBukkitSender(subject);
        if (sender == null) {
            return defaultValue == PermissionDefault.TRUE || defaultValue == PermissionDefault.NOT_OP;
        }

        String n = node.trim();
        Permission registered = sender.getServer().getPluginManager().getPermission(n);
        if (registered != null || sender.isPermissionSet(n)) {
            return sender.hasPermission(n);
        }
        return applyDefault(sender, defaultValue);
    }

    private static boolean applyDefault(CommandSender sender, PermissionDefault def) {
        switch (def) {
            case TRUE:
                return true;
            case FALSE:
                return false;
            case NOT_OP:
                return !sender.isOp();
            case OP:
            default:
                return sender.isOp();
        }
    }

    private static CommandSender asBukkitSender(Object subject) {
        if (subject instanceof CommandSender) return (CommandSender) subject;
        if (subject instanceof ru.pml.api.command.v1.CommandSender) {
            Object nativeHandle = ((ru.pml.api.command.v1.CommandSender) subject).nativeHandle();
            if (nativeHandle instanceof CommandSender) return (CommandSender) nativeHandle;
        }
        return null;
    }

    @Override
    public void register(@NotNull PermissionNode node) {
        registry.register(node);
        registerBukkitPermission(node);
    }

    private static void registerBukkitPermission(PermissionNode node) {
        try {
            org.bukkit.plugin.PluginManager pm = org.bukkit.Bukkit.getPluginManager();
            if (pm == null) return;
            if (pm.getPermission(node.node()) != null) return;
            org.bukkit.permissions.PermissionDefault def;
            switch (node.defaultValue()) {
                case TRUE: def = org.bukkit.permissions.PermissionDefault.TRUE; break;
                case FALSE: def = org.bukkit.permissions.PermissionDefault.FALSE; break;
                case NOT_OP: def = org.bukkit.permissions.PermissionDefault.NOT_OP; break;
                case OP:
                default: def = org.bukkit.permissions.PermissionDefault.OP; break;
            }
            Permission perm = new Permission(node.node(), node.description(), def);
            pm.addPermission(perm);
        } catch (Throwable ignored) {
            // Permission may already exist or plugin manager not ready.
        }
    }

    @Override
    public @NotNull java.util.Collection<PermissionNode> nodes() {
        return registry.nodes();
    }

    @Override
    public @NotNull ru.pml.api.permission.v1.PermissionDecision resolve(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (subject == null || node == null || node.trim().isEmpty() || defaultValue == null) {
            return new ru.pml.api.permission.v1.PermissionDecision(false, "invalid", defaultValue == null ? PermissionDefault.FALSE : defaultValue, node == null ? "unknown" : node);
        }
        CommandSender sender = asBukkitSender(subject);
        String n = node.trim();
        if (sender == null) {
            boolean allowed = defaultValue == PermissionDefault.TRUE || defaultValue == PermissionDefault.NOT_OP;
            return new ru.pml.api.permission.v1.PermissionDecision(allowed, "default", defaultValue, n);
        }
        Permission registered = sender.getServer().getPluginManager().getPermission(n);
        if (registered != null || sender.isPermissionSet(n)) {
            return new ru.pml.api.permission.v1.PermissionDecision(sender.hasPermission(n), "bukkit", defaultValue, n);
        }
        boolean allowed = applyDefault(sender, defaultValue);
        return new ru.pml.api.permission.v1.PermissionDecision(allowed, "bukkit-default", defaultValue, n);
    }

    @Override
    public @NotNull String resolveInfo(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        ru.pml.api.permission.v1.PermissionDecision d = resolve(subject, node, defaultValue);
        return (d.allowed() ? "allowed" : "denied") + " (" + d.source() + ", default=" + d.defaultValue() + ")";
    }
}
