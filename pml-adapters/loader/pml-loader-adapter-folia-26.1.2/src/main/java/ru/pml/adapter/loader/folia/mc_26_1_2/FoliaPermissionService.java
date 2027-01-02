package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.permission.v1.PermissionContext;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.core.permission.v1.PermissionRegistry;
import ru.pml.loader.api.Logger;

import java.util.LinkedHashSet;
import java.util.Set;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class FoliaPermissionService implements PermissionService {

    private final PermissionRegistry registry = new PermissionRegistry();

    @Override
    public boolean check(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (subject == null) throw new IllegalArgumentException("subject must not be null");
        if (node == null || node.trim().isEmpty()) throw new IllegalArgumentException("node must not be empty");
        if (defaultValue == null) throw new IllegalArgumentException("defaultValue must not be null");
        return resolve(PermissionContext.of(subject), node, defaultValue).allowed();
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
    }

    @Override
    public @NotNull Collection<PermissionNode> nodes() {
        return registry.nodes();
    }

    @Override
    public @NotNull Collection<String> groups(@NotNull Object subject) {
        CommandSender sender = asBukkitSender(subject);
        if (sender == null) return Collections.emptyList();
        return registry.subjectGroups(sender.getName());
    }

    @Override
    public @NotNull Collection<ru.pml.api.permission.v1.PermissionGroup> groups() { return registry.groups(); }

    @Override
    public void defineGroup(@NotNull ru.pml.api.permission.v1.PermissionGroup group) {
        registry.registerGroup(group);
        try { saveState(); } catch (Exception e) { Logger.get("PML").warn("Failed to save permission state after defineGroup", e); }
    }

    @Override
    public void assignGroup(@NotNull String subjectKey, @NotNull String group) {
        registry.addSubjectGroup(subjectKey, group);
        try { saveState(); } catch (Exception e) { Logger.get("PML").warn("Failed to save permission state after assignGroup", e); }
    }

    @Override
    public void unassignGroup(@NotNull String subjectKey, @NotNull String group) {
        registry.unassignSubjectGroup(subjectKey, group);
        try { saveState(); } catch (Exception e) { Logger.get("PML").warn("Failed to save permission state after unassignGroup", e); }
    }

    @Override
    public void removeGroup(@NotNull String name) {
        registry.removeGroup(name);
        try { saveState(); } catch (Exception e) { Logger.get("PML").warn("Failed to save permission state after removeGroup", e); }
    }

    @Override
    public @NotNull Map<String, Set<String>> assignments() { return registry.assignments(); }

    @Override
    public void saveState() throws java.io.IOException {
        registry.saveTo(Paths.get("plugins","PML","permissions.properties"));
    }

    @Override
    public void loadState() throws java.io.IOException {
        registry.loadFrom(Paths.get("plugins","PML","permissions.properties"));
    }

    @Override
    public @NotNull PermissionDecision resolve(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        return resolve(PermissionContext.of(subject), node, defaultValue);
    }

    @Override
    public @NotNull PermissionDecision resolve(@NotNull PermissionContext context, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (context == null || node == null || node.trim().isEmpty() || defaultValue == null) {
            return new PermissionDecision(false, "invalid", defaultValue == null ? PermissionDefault.FALSE : defaultValue, node == null ? "unknown" : node);
        }
        String n = node.trim();
        CommandSender sender = asBukkitSender(context.subject());
        List<String> trace = new ArrayList<String>();
        trace.add("node="+n);
        trace.add("world="+safe(context.world()));
        if (sender == null) {
            PermissionDecision group = resolveGroups(context, n, defaultValue);
            if (group != null) return withTrace(group, trace);
            boolean allowed = defaultValue == PermissionDefault.TRUE || defaultValue == PermissionDefault.NOT_OP;
            trace.add("default="+defaultValue);
            return new PermissionDecision(allowed, "default(no-subject)", defaultValue, n, trace);
        }

        Permission registered = sender.getServer().getPluginManager().getPermission(n);
        boolean hasExplicit = registered != null || sender.isPermissionSet(n);
        PermissionDecision group = resolveGroups(context, n, defaultValue);
        if (hasExplicit) {
            boolean allowed = sender.hasPermission(n);
            trace.add("bukkit-explicit="+allowed);
            return new PermissionDecision(allowed, "bukkit-explicit", defaultValue, n, trace);
        }

        if (group != null) return withTrace(group, trace);

        boolean allowed = applyDefault(sender, defaultValue);
        trace.add("bukkit-default="+allowed);
        return new PermissionDecision(allowed, "bukkit-default(world=" + safe(context.world()) + ")", defaultValue, n, trace);
    }

    private PermissionDecision resolveGroups(PermissionContext context, String node, PermissionDefault def) {
        Set<String> groups = new LinkedHashSet<String>();
        if (context.groups() != null) groups.addAll(context.groups());
        if (context.playerName() != null && !context.playerName().trim().isEmpty()) groups.addAll(registry.subjectGroups(context.playerName()));
        if (context.playerId() != null) groups.addAll(registry.subjectGroups(context.playerId().toString()));
        if (groups.isEmpty()) return null;
        return registry.resolveGroup(groups, node, def);
    }


    private static PermissionDecision withTrace(PermissionDecision d, List<String> base) {
        if (d == null) return null;
        List<String> t = new ArrayList<String>(base);
        t.addAll(d.trace());
        return new PermissionDecision(d.allowed(), d.source(), d.defaultValue(), d.node(), t);
    }
    private static String safe(String s) { return s == null ? "" : s; }

    @Override
    public @NotNull String resolveInfo(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        PermissionDecision d = resolve(subject, node, defaultValue);
        return (d.allowed() ? "allowed" : "denied") + " (" + d.source() + ", default=" + d.defaultValue() + ")";
    }
}
