package ru.pml.loader.api.version;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Одно ограничение: `>=1.0.0`, `<2.0`, `=1.2`, `!=1.3` или `*`. */
public final class VersionConstraint {

    private static final String[] OPERATORS = {">=", "<=", "!=", ">", "<", "="};

    private final String operator;
    private final Version version;

    private VersionConstraint(String operator, Version version) {
        this.operator = operator;
        this.version = version;
    }

    /** Парсит ограничение. @param spec строка (может быть {@code null}) @return ограничение (не {@code null}) */
    public static @NotNull VersionConstraint parse(@Nullable String spec) {
        String text = spec == null ? "" : spec.trim();
        // null/"" означают любое ограничение; пустые сегменты списка отфильтровываются в VersionRange.
        if (text.isEmpty() || "*".equals(text) || "x".equalsIgnoreCase(text)) {
            return new VersionConstraint("*", null);
        }
        for (String op : OPERATORS) {
            if (text.startsWith(op)) {
                return new VersionConstraint(op, Version.parse(text.substring(op.length()).trim()));
            }
        }
        return new VersionConstraint("=", Version.parse(text));
    }

    /** Проверяет версию. @param candidate версия (не {@code null}) @return {@code true}, если подходит */
    public boolean matches(@NotNull Version candidate) {
        if ("*".equals(operator)) {
            return true;
        }
        int comparison = candidate.compareTo(version);
        if (">=".equals(operator)) {
            return comparison >= 0;
        }
        if ("<=".equals(operator)) {
            return comparison <= 0;
        }
        if (">".equals(operator)) {
            return comparison > 0;
        }
        if ("<".equals(operator)) {
            return comparison < 0;
        }
        if ("!=".equals(operator)) {
            return comparison != 0;
        }
        return comparison == 0;
    }

    @Override
    public @NotNull String toString() {
        return "*".equals(operator) ? "*" : operator + version;
    }
}
