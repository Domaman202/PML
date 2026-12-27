package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

/**
 * Portable permission checks for PML.
 *
 * <p>{@code subject} is platform-specific (e.g. command sender/player handle)
 * or a wrapper object understood by the active adapter.</p>
 */
@Stable
public interface PermissionService {

    @AnyThread
    boolean check(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue);

    @AnyThread
    default boolean check(@NotNull Object subject, @NotNull String node) {
        return check(subject, node, PermissionDefault.OP);
    }
}
