package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

import java.util.Collection;
import java.util.Collections;

/**
 * Портативные проверки прав для PML.
 *
 * <p>{@code subject} — платформенный объект (например, command sender/player handle)
 * или обёртка, которую понимает активный адаптер.</p>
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
     * Регистрирует метаданные permission-ноды (опционально, для диагностики/help).
     */
    @AnyThread
    default void register(@NotNull PermissionNode node) {
        // optional
    }

    /**
     * Зарегистрированные метаданные permission-нод.
     */
    @AnyThread
    default @NotNull Collection<PermissionNode> nodes() {
        return Collections.emptyList();
    }

    /**
     * Возвращает краткую информацию о том, как было разрешено право (для диагностики).
     */
    @AnyThread
    default @NotNull String resolveInfo(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        return check(subject, node, defaultValue) ? "allowed (default)" : "denied (default)";
    }
}
