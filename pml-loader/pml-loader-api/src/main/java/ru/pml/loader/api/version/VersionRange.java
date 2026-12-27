package ru.pml.loader.api.version;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Несколько ограничений через запятую: `>=1.0,<2.0`. */
public final class VersionRange {

    /** Диапазон, принимающий любую версию. */
    public static final @NotNull VersionRange ANY = new VersionRange(
            Collections.singletonList(VersionConstraint.parse("*")));

    private final List<VersionConstraint> constraints;

    private VersionRange(List<VersionConstraint> constraints) {
        this.constraints = Collections.unmodifiableList(new ArrayList<VersionConstraint>(constraints));
    }

    /** Парсит диапазон. @param spec строка ограничений (может быть {@code null}/пустой/*) @return диапазон (не {@code null}) */
    public static @NotNull VersionRange parse(@Nullable String spec) {
        if (spec == null || spec.trim().isEmpty() || "*".equals(spec.trim())) {
            return ANY;
        }
        List<VersionConstraint> parsed = new ArrayList<VersionConstraint>();
        for (String part : spec.split(",")) {
            if (part.trim().isEmpty()) {
                // Пустой сегмент (например, ">=1.0,,<2.0") не должен превращаться в "*".
                continue;
            }
            parsed.add(VersionConstraint.parse(part));
        }
        return new VersionRange(parsed);
    }

    /** Проверяет версию. @param candidate версия (может быть {@code null}) @return {@code true}, если подходит */
    public boolean matches(@Nullable Version candidate) {
        if (candidate == null) {
            return false;
        }
        for (VersionConstraint constraint : constraints) {
            if (!constraint.matches(candidate)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public @NotNull String toString() {
        StringBuilder text = new StringBuilder();
        for (VersionConstraint constraint : constraints) {
            if (text.length() > 0) {
                text.append(',');
            }
            text.append(constraint);
        }
        return text.toString();
    }
}
