package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Портативные проверки прав для PML.
 *
 * <p>{@code subject} — платформенный объект (например, command sender/player handle)
 * или обёртка, которую понимает активный адаптер.</p>
 *
 * <p>Контракт разрешения (рекомендуемый для адаптеров): явное решение платформы (allow/deny)
 * имеет приоритет, затем явное решение PML-групп/assignment'ов, затем platform/vanilla default
 * и {@link PermissionDefault}. Реализации должны возвращать согласованный результат из
 * {@link #check(Object, String, PermissionDefault)} и {@link #resolve(Object, String, PermissionDefault)}.</p>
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
     * Удобная регистрация метаданных permission-ноды.
     *
     * @param node         имя ноды
     * @param def          значение по умолчанию
     * @param description  описание ноды (может быть {@code null})
     */
    @AnyThread
    default void register(@NotNull String node, @NotNull PermissionDefault def, @Nullable String description) {
        register(PermissionNode.of(node, def, description));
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

    /**
     * Выполняет проверку права и возвращает структурированный результат.
     *
     * <p>Реализация по умолчанию строит результат поверх {@link #check(Object, String, PermissionDefault)}
     * и {@link #resolveInfo(Object, String, PermissionDefault)}.</p>
     *
     * @param subject      субъект проверки
     * @param node         permission-нода
     * @param defaultValue значение по умолчанию
     * @return структурированное решение
     */
    @AnyThread
    default @NotNull PermissionDecision resolve(@NotNull Object subject, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        boolean allowed = check(subject, node, defaultValue);
        String source = resolveInfo(subject, node, defaultValue);
        return new PermissionDecision(allowed, source, defaultValue, node);
    }

    /**
     * Контекстная проверка (player/world/groups/атрибуты). По умолчанию делегирует в subject-based проверку.
     */
    @AnyThread
    default @NotNull PermissionDecision resolve(@NotNull PermissionContext context, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        return resolve(context.subject(), node, defaultValue);
    }

    /** Контекстная проверка с результатом (причина в {@link PermissionDecision#source()}). */
    @AnyThread
    default @NotNull PermissionDecision hasPermission(@NotNull PermissionContext context, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        return resolve(context, node, defaultValue);
    }

    /** Контекстная проверка (true/false). */
    @AnyThread
    default boolean check(@NotNull PermissionContext context, @NotNull String node, @NotNull PermissionDefault defaultValue) {
        return resolve(context, node, defaultValue).allowed();
    }

    /** Контекстная проверка (default OP). */
    @AnyThread
    default boolean hasPermission(@NotNull PermissionContext context, @NotNull String node) {
        return check(context, node, PermissionDefault.OP);
    }

    /**
     * Группы субъекта (для наследования/контекстных проверок). По умолчанию пусто.
     */
    @AnyThread
    default @NotNull Collection<String> groups(@NotNull Object subject) {
        return Collections.emptyList();
    }

    /** Все группы. */
    @AnyThread
    default @NotNull Collection<PermissionGroup> groups() { return Collections.emptyList(); }

    /** Создать/обновить группу. */
    @AnyThread
    default void defineGroup(@NotNull PermissionGroup group) throws Exception { /* optional */ }

    /** Назначить группу субъекту (по имени/uuid ключу). */
    @AnyThread
    default void assignGroup(@NotNull String subjectKey, @NotNull String group) throws Exception { /* optional */ }

    /** Убрать группу у субъекта. */
    @AnyThread
    default void unassignGroup(@NotNull String subjectKey, @NotNull String group) throws Exception { /* optional */ }
    /** Удалить группу (v2.1). */
    default void removeGroup(@NotNull String name) throws Exception { /* optional */ }

    /** Назначения subject -> groups (v2.1, для отладки/команд). */
    default @NotNull Map<String, Set<String>> assignments() { return Collections.emptyMap(); }

    /** Сохранить состояние групп/назначений (если поддерживается). */
    @AnyThread
    default void saveState() throws Exception { /* optional */ }

    /** Загрузить состояние групп/назначений (если поддерживается). */
    @AnyThread
    default void loadState() throws Exception { /* optional */ }
}
