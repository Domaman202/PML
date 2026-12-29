package ru.pml.api.permission.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Структурированный результат проверки права.
 */
public final class PermissionDecision {

    private final boolean allowed;
    private final String source;
    private final PermissionDefault defaultValue;
    private final String node;
    private final List<String> trace;

    /**
     * Создаёт структурированный результат проверки права.
     *
     * @param allowed      итоговое решение (разрешено/запрещено)
     * @param source       источник/пояснение решения (например, провайдер или fallback)
     * @param defaultValue значение по умолчанию, использованное при резолве
     * @param node         проверяемая permission-нода
     */
    public PermissionDecision(boolean allowed,
                              @NotNull String source,
                              @NotNull PermissionDefault defaultValue,
                              @NotNull String node) {
        this(allowed, source, defaultValue, node, null);
    }

    public PermissionDecision(boolean allowed,
                              @NotNull String source,
                              @NotNull PermissionDefault defaultValue,
                              @NotNull String node,
                              @Nullable List<String> trace) {
        this.allowed = allowed;
        this.source = Objects.requireNonNull(source, "source");
        this.defaultValue = Objects.requireNonNull(defaultValue, "defaultValue");
        String normalizedNode = Objects.requireNonNull(node, "node").trim();
        if (normalizedNode.isEmpty()) {
            throw new IllegalArgumentException("node must not be empty");
        }
        this.node = normalizedNode;
        if (trace == null || trace.isEmpty()) this.trace = Collections.emptyList();
        else this.trace = Collections.unmodifiableList(new ArrayList<String>(trace));
    }

    /** @return итоговое решение (разрешено/запрещено) */
    public boolean allowed() {
        return allowed;
    }

    /** @return источник/пояснение решения */
    public @NotNull String source() {
        return source;
    }

    /** @return причина/пояснение решения (alias для {@link #source()}). */
    public @NotNull String reason() {
        return source;
    }

    /** @return значение по умолчанию, использованное при резолве */
    public @NotNull PermissionDefault defaultValue() {
        return defaultValue;
    }

    /** @return проверяемая permission-нода */
    public @NotNull String node() {
        return node;
    }

    /** Трассировка/цепочка решения для отладки. */
    public @NotNull List<String> trace() { return trace; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PermissionDecision)) return false;
        PermissionDecision that = (PermissionDecision) o;
        return allowed == that.allowed
                && source.equals(that.source)
                && defaultValue == that.defaultValue
                && node.equals(that.node);
    }

    @Override
    public int hashCode() {
        return Objects.hash(Boolean.valueOf(allowed), source, defaultValue, node);
    }

    @Override
    public String toString() {
        return "PermissionDecision{" +
                "allowed=" + allowed +
                ", source='" + source + '\'' +
                ", defaultValue=" + defaultValue +
                ", node='" + node + '\'' +
                '}';
    }
}
