package ru.pml.adapter.loader.fabric.mc_26_1_2;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Entity;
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

final class FabricPermissionService implements PermissionService {

    private final PermissionRegistry registry = new PermissionRegistry();

    @Override
    public boolean check(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (subject == null) throw new IllegalArgumentException("subject must not be null");
        if (node == null || node.trim().isEmpty()) throw new IllegalArgumentException("node must not be empty");
        if (defaultValue == null) throw new IllegalArgumentException("defaultValue must not be null");
        return resolve(PermissionContext.of(subject), node, defaultValue).allowed();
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
    public @NotNull Collection<PermissionNode> nodes() {
        return registry.nodes();
    }

    @Override
    public @NotNull Collection<String> groups(@NotNull Object subject) {
        CommandSourceStack source = asCommandSource(subject);
        if (source != null && source.getPlayer() != null) {
            return registry.subjectGroups(source.getPlayer().getGameProfile().name());
        }
        Entity e = asEntity(subject);
        if (e != null) return registry.subjectGroups(e.getName().getString());
        return Collections.emptyList();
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
        registry.saveTo(Paths.get("config","pml-permissions.properties"));
    }

    @Override
    public void loadState() throws java.io.IOException {
        registry.loadFrom(Paths.get("config","pml-permissions.properties"));
    }

    @Override
    public @NotNull String resolveInfo(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        PermissionDecision d = resolve(subject, node, defaultValue);
        return (d.allowed() ? "allowed" : "denied") + " (" + d.source() + ", default=" + d.defaultValue() + ")";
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
        List<String> trace = new ArrayList<String>();
        trace.add("node="+n);
        trace.add("world="+safe(context.world()));
        CommandSourceStack source = asCommandSource(context.subject());
        if (source != null) {
            TriState tri = Permissions.getPermissionValue(source, n);
            PermissionDecision group = resolveGroups(context, n, defaultValue);
            if (tri == TriState.TRUE) {
                trace.add("fabric-permissions-api="+tri);
                return new PermissionDecision(true, "fabric-permissions-api(world=" + safe(context.world()) + ")", defaultValue, n, trace);
            }
            if (tri == TriState.FALSE) {
                trace.add("fabric-permissions-api="+tri);
                return new PermissionDecision(false, "fabric-permissions-api(world=" + safe(context.world()) + ")", defaultValue, n, trace);
            }
            if (group != null) {
                trace.add("fabric-permissions-api="+tri);
                return withTrace(group, trace);
            }
            boolean allowed = checkSource(source, n, defaultValue);
            trace.add("vanilla="+allowed);
            return new PermissionDecision(allowed, "vanilla(world=" + safe(context.world()) + ")", defaultValue, n, trace);
        }
        Entity entity = asEntity(context.subject());
        if (entity != null) {
            TriState tri = Permissions.getPermissionValue(entity, n);
            PermissionDecision group = resolveGroups(context, n, defaultValue);
            if (tri == TriState.TRUE) {
                trace.add("fabric-permissions-api="+tri);
                return new PermissionDecision(true, "fabric-permissions-api(world=" + safe(context.world()) + ")", defaultValue, n, trace);
            }
            if (tri == TriState.FALSE) {
                trace.add("fabric-permissions-api="+tri);
                return new PermissionDecision(false, "fabric-permissions-api(world=" + safe(context.world()) + ")", defaultValue, n, trace);
            }
            if (group != null) {
                trace.add("fabric-permissions-api="+tri);
                return withTrace(group, trace);
            }
            boolean allowed = checkEntity(entity, n, defaultValue);
            trace.add("vanilla="+allowed);
            return new PermissionDecision(allowed, "vanilla(world=" + safe(context.world()) + ")", defaultValue, n, trace);
        }
        PermissionDecision group = resolveGroups(context, n, defaultValue);
        if (group != null) return withTrace(group, trace);
        boolean allowed = defaultValue == PermissionDefault.TRUE || defaultValue == PermissionDefault.NOT_OP;
        trace.add("default="+defaultValue);
        return new PermissionDecision(allowed, "default(no-subject)", defaultValue, n, trace);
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
}
