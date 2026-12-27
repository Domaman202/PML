package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

import java.util.Collection;
import java.util.Collections;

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

    /**
     * Registers permission node metadata (optional, for diagnostics/help).
     */
    @AnyThread
    default void register(@NotNull PermissionNode node) {
        // optional
    }

    /**
     * Registered permission node metadata.
     */
    @AnyThread
    default @NotNull Collection<PermissionNode> nodes() {
        return Collections.emptyList();
    }
}
