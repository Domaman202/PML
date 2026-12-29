package ru.pml.core.permission.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionGroup;
import ru.pml.api.permission.v1.PermissionNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Потокобезопасный реестр метаданных permission-нод.
 */
public final class PermissionRegistry {

    private final Map<String, PermissionNode> nodes = new LinkedHashMap<String, PermissionNode>();
    private final Map<String, PermissionGroup> groups = new LinkedHashMap<String, PermissionGroup>();
    private final Map<String, Set<String>> subjectGroups = new LinkedHashMap<String, Set<String>>();
    private final Object lock = new Object();

    public void register(@NotNull PermissionNode node) {
        if (node == null) throw new IllegalArgumentException("node must not be null");
        synchronized (lock) {
            nodes.put(node.node().trim().toLowerCase(), node);
        }
    }

    public @NotNull Collection<PermissionNode> nodes() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<PermissionNode>(nodes.values()));
        }
    }

    public void registerGroup(@NotNull PermissionGroup group) {
        if (group == null) throw new IllegalArgumentException("group must not be null");
        synchronized (lock) {
            groups.put(group.name().trim().toLowerCase(), group);
        }
    }

    public @NotNull Collection<PermissionGroup> groups() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<PermissionGroup>(groups.values()));
        }
    }

    public void addSubjectGroup(@NotNull String subjectKey, @NotNull String group) {
        String k = norm(subjectKey);
        String g = norm(group);
        if (k.isEmpty() || g.isEmpty()) return;
        synchronized (lock) {
            Set<String> set = subjectGroups.get(k);
            if (set == null) { set = new LinkedHashSet<String>(); subjectGroups.put(k, set); }
            set.add(g);
        }
    }

    public @NotNull Set<String> subjectGroups(@NotNull String subjectKey) {
        String k = norm(subjectKey);
        synchronized (lock) {
            Set<String> set = subjectGroups.get(k);
            if (set == null) return Collections.emptySet();
            return Collections.unmodifiableSet(new LinkedHashSet<String>(set));
        }
    }

    /**
     * Разрешает право по группам/наследованию. Возвращает null, если явного решения нет.
     */
    public PermissionDecision resolveGroup(@NotNull Set<String> directGroups, @NotNull String node, @NotNull PermissionDefault def) {
        String n = node == null ? "" : node.trim();
        if (n.isEmpty()) return null;
        synchronized (lock) {
            LinkedHashSet<String> visited = new LinkedHashSet<String>();
            ArrayList<String> queue = new ArrayList<String>();
            for (String g : directGroups) {
                String ng = norm(g);
                if (!ng.isEmpty()) queue.add(ng);
            }
            // BFS по наследованию; ближайшее явное правило выигрывает.
            for (int i = 0; i < queue.size(); i++) {
                String g = queue.get(i);
                if (!visited.add(g)) continue;
                PermissionGroup group = groups.get(g);
                if (group == null) continue;
                Boolean v = matchNode(group.permissions(), n);
                if (v != null) {
                    return new PermissionDecision(v.booleanValue(), "group:" + group.name(), def, n);
                }
                for (String p : group.parents()) {
                    String np = norm(p);
                    if (!np.isEmpty() && !visited.contains(np)) queue.add(np);
                }
            }
        }
        return null;
    }

    private static Boolean matchNode(Map<String, Boolean> perms, String node) {
        if (perms == null || perms.isEmpty()) return null;
        // exact
        Boolean exact = perms.get(node);
        if (exact != null) return exact;
        // case-insensitive exact
        for (Map.Entry<String, Boolean> e : perms.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(node)) return e.getValue();
        }
        // wildcard inheritance: a.b.* or *
        String bestKey = null;
        Boolean bestVal = null;
        for (Map.Entry<String, Boolean> e : perms.entrySet()) {
            String k = e.getKey();
            if (k == null) continue;
            String kk = k.trim();
            if ("*".equals(kk) || "*.*".equals(kk)) {
                if (bestKey == null) { bestKey = kk; bestVal = e.getValue(); }
                continue;
            }
            if (kk.endsWith(".*")) {
                String prefix = kk.substring(0, kk.length() - 1); // keep trailing dot
                if (node.startsWith(prefix) || node.equals(kk.substring(0, kk.length() - 2))) {
                    if (bestKey == null || kk.length() > bestKey.length()) { bestKey = kk; bestVal = e.getValue(); }
                }
            }
        }
        return bestVal;
    }

    private static String norm(String s) { return s == null ? "" : s.trim().toLowerCase(); }
}
