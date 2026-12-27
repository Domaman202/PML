package ru.pml.core.permission.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;

import java.util.Collection;

/**
 * Fallback-реализация сервиса прав. Платформенные адаптеры должны заменять её нативной интеграцией.
 */
public final class DefaultPermissionService implements PermissionService {

    private final PermissionRegistry registry = new PermissionRegistry();

    @Override
    public boolean check(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        if (subject == null) throw new IllegalArgumentException("subject must not be null");
        if (node == null) throw new IllegalArgumentException("node must not be null");
        if (defaultValue == null) throw new IllegalArgumentException("defaultValue must not be null");
        switch (defaultValue) {
            case TRUE:
            case NOT_OP:
                return true;
            case FALSE:
            case OP:
            default:
                return false;
        }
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
    public @NotNull String resolveInfo(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        return check(subject, node, defaultValue) ? "allowed (fallback-default)" : "denied (fallback-default)";
    }

    @Override
    public @NotNull PermissionDecision resolve(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        boolean allowed = check(subject, node, defaultValue);
        return new PermissionDecision(allowed, allowed ? "fallback-default" : "fallback-default", defaultValue, node);
    }
}
