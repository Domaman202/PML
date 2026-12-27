package ru.pml.loader.api.version;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Objects;

/** Простая версия `major.minor.patch[-qualifier]` без внешних зависимостей. */
public final class Version implements Comparable<Version> {

    private final int[] parts;
    private final String qualifier;

    private Version(int[] parts, String qualifier) {
        this.parts = parts;
        this.qualifier = qualifier;
    }

    /** Парсит версию. @param text строка версии (не {@code null}) @return версия @throws IllegalArgumentException если формат невалиден */
    public static @NotNull Version parse(@NotNull String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty version");
        }
        String value = text.trim();
        String qualifier = "";
        int dash = value.indexOf('-');
        if (dash >= 0) {
            qualifier = value.substring(dash + 1);
            value = value.substring(0, dash);
        }
        String[] chunks = value.split("\\.");
        int[] numbers = new int[chunks.length];
        for (int i = 0; i < chunks.length; i++) {
            try {
                numbers[i] = Integer.parseInt(chunks[i].trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid version: " + text, e);
            }
        }
        return new Version(numbers, qualifier);
    }

    public int major() {
        return parts.length > 0 ? parts[0] : 0;
    }

    public int minor() {
        return parts.length > 1 ? parts[1] : 0;
    }

    public int patch() {
        return parts.length > 2 ? parts[2] : 0;
    }

    /** @return квалификатор (не {@code null}, может быть пустым) */
    public @NotNull String qualifier() {
        return qualifier;
    }

    /** {@inheritDoc} */
    @Override
    public int compareTo(@NotNull Version other) {
        int length = Math.max(parts.length, other.parts.length);
        for (int i = 0; i < length; i++) {
            int a = i < parts.length ? parts[i] : 0;
            int b = i < other.parts.length ? other.parts[i] : 0;
            if (a != b) {
                return Integer.compare(a, b);
            }
        }
        if (qualifier.isEmpty() && !other.qualifier.isEmpty()) {
            return 1;
        }
        if (!qualifier.isEmpty() && other.qualifier.isEmpty()) {
            return -1;
        }
        return compareQualifiers(qualifier, other.qualifier);
    }

    /** Числовые сегменты (`beta.10`) сравниваются как числа, не как строки. */
    private static int compareQualifiers(String left, String right) {
        String[] a = left.split("[.-]");
        String[] b = right.split("[.-]");
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            String x = i < a.length ? a[i] : "";
            String y = i < b.length ? b[i] : "";
            boolean xNum = isDigits(x);
            boolean yNum = isDigits(y);
            int result;
            if (xNum && yNum) {
                if (x.length() != y.length()) {
                    result = x.length() < y.length() ? -1 : 1;
                } else {
                    result = x.compareTo(y);
                }
            } else if (xNum != yNum) {
                result = xNum ? -1 : 1;
            } else {
                result = x.compareToIgnoreCase(y);
            }
            if (result != 0) {
                return result;
            }
        }
        return 0;
    }

    private static boolean isDigits(String value) {
        if (value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Version)) {
            return false;
        }
        return compareTo((Version) o) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(major(), minor(), patch(), qualifier.toLowerCase(Locale.ROOT));
    }

    @Override
    public @NotNull String toString() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                text.append('.');
            }
            text.append(parts[i]);
        }
        if (!qualifier.isEmpty()) {
            text.append('-').append(qualifier);
        }
        return text.toString();
    }
}
