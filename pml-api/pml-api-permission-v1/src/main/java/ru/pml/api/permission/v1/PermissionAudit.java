package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.permission.v1.PermissionDecision;

import java.util.List;
import ru.pml.api.permission.v1.PermissionContext;
import ru.pml.api.permission.v1.PermissionDefault;

/** Расширенная трассировка решения (Decision chain) для отладки. */
public interface PermissionAudit {
    @NotNull PermissionDecision resolveWithTrace(@NotNull PermissionContext context,
                                                 @NotNull String node,
                                                 @NotNull PermissionDefault def);
    @NotNull List<String> explain(@NotNull PermissionDecision decision);
}
