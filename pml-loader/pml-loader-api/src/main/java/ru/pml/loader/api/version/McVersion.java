package ru.pml.loader.api.version;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * Версия Minecraft с epoch-семантикой. В отличие от общего {@code Version},
 * понимает как {@code 1.20.5}, так и календарную схему {@code 26.1}.
 */
public final class McVersion implements Comparable<McVersion> {

    private final int[] parts;
    private final String raw;

    /** Заглушка для контекстов без заданной версии Minecraft. */
    /** Заглушка для контекстов без заданной версии Minecraft. */
    public static final @NotNull McVersion UNKNOWN = new McVersion(new int[] {0}, "unknown");

    private McVersion(int[] parts, String raw) {
        this.parts = parts;
        this.raw = raw;
    }

    /** Парсит версию Minecraft. @param value строка (не {@code null}) @return версия @throws IllegalArgumentException если формат невалиден */
    public static @NotNull McVersion of(@NotNull String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Minecraft version is required");
        }
        String raw = value.trim();
        String main = raw;
        int dash = main.indexOf('-');
        if (dash >= 0) {
            main = main.substring(0, dash);
        }
        String[] tokens = main.split("\\.");
        int[] parts = new int[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            StringBuilder digits = new StringBuilder();
            for (char c : tokens[i].toCharArray()) {
                if (!Character.isDigit(c)) {
                    break;
                }
                digits.append(c);
            }
            if (digits.length() == 0) {
                throw new IllegalArgumentException("Invalid Minecraft version: " + raw);
            }
            parts[i] = Integer.parseInt(digits.toString());
        }
        int length = parts.length;
        while (length > 1 && parts[length - 1] == 0) {
            length--;
        }
        return new McVersion(Arrays.copyOf(parts, length), raw);
    }

    /** {@link #of(String)} с мягким fallback на {@link #UNKNOWN}. */
    /** {@link #of(String)} с мягким fallback на {@link #UNKNOWN}. @param value строка (может быть {@code null}) @return версия (не {@code null}) */
    public static @NotNull McVersion ofLenient(@Nullable String value) {
        try {
            return of(value);
        } catch (IllegalArgumentException e) {
            return UNKNOWN;
        }
    }

    public int major() {
        return parts[0];
    }

    public int minor() {
        return parts.length > 1 ? parts[1] : 0;
    }

    public int patch() {
        return parts.length > 2 ? parts[2] : 0;
    }

    /** Эпоха из архитектуры: LEGACY … CALENDAR. */
    /** @return эпоха версии (не {@code null}) */
    public @NotNull McEpoch epoch() {
        return McEpoch.of(this);
    }

    /** @param other версия-граница @return {@code true} если эта версия >= other */
    public boolean atLeast(@NotNull String other) {
        return compareTo(of(other)) >= 0;
    }

    /** @param other версия-граница @return {@code true} если эта версия <= other */
    public boolean atMost(@NotNull String other) {
        return compareTo(of(other)) <= 0;
    }

    /** @param from нижняя граница @param to верхняя граница @return {@code true} если в диапазоне */
    public boolean between(@NotNull String from, @NotNull String to) {
        return atLeast(from) && atMost(to);
    }

    @Override
    public int compareTo(@NotNull McVersion other) {
        int length = Math.max(parts.length, other.parts.length);
        for (int i = 0; i < length; i++) {
            int left = i < parts.length ? parts[i] : 0;
            int right = i < other.parts.length ? other.parts[i] : 0;
            if (left != right) {
                return Integer.compare(left, right);
            }
        }
        return 0;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof McVersion)) {
            return false;
        }
        return Arrays.equals(parts, ((McVersion) o).parts);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(parts);
    }

    @Override
    public @NotNull String toString() {
        return raw;
    }
}
