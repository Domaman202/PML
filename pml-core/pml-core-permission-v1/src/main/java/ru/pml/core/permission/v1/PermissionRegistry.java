package ru.pml.core.permission.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.permission.v1.PermissionNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Потокобезопасный реестр метаданных permission-нод.
 */
public final class PermissionRegistry {

    private final Map<String, PermissionNode> nodes = new LinkedHashMap<String, PermissionNode>();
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
}
