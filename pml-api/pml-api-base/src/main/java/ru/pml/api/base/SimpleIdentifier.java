package ru.pml.api.base;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/** Эталонная реализация {@link Identifier} без Minecraft-зависимостей. */
@Stable
public final class SimpleIdentifier implements Identifier {

    /** Пустой sentinel-идентификатор. */
    public static final @NotNull SimpleIdentifier EMPTY = new SimpleIdentifier("", "");

    private static final String NAMESPACE_PATTERN = "[a-z0-9_.-]+";
    private static final String PATH_PATTERN = "[a-z0-9_./-]+";

    private final @NotNull String namespace;
    private final @NotNull String path;

    private SimpleIdentifier(@NotNull String namespace, @NotNull String path) {
        this.namespace = namespace;
        this.path = path;
    }

    /**
     * Создаёт идентификатор из namespace и path.
     *
     * @param namespace namespace (не {@code null}, формат {@code [a-z0-9_.-]+})
     * @param path path (не {@code null}, формат {@code [a-z0-9_./-]+})
     * @return новый идентификатор
     * @throws IllegalArgumentException если значения {@code null} или невалидны
     */
    public static @NotNull SimpleIdentifier of(@NotNull String namespace, @NotNull String path) {
        if (namespace == null || !namespace.matches(NAMESPACE_PATTERN)) {
            throw new IllegalArgumentException("Invalid identifier namespace: " + namespace);
        }
        if (path == null || !path.matches(PATH_PATTERN)) {
            throw new IllegalArgumentException("Invalid identifier path: " + path);
        }
        return new SimpleIdentifier(namespace, path);
    }

    /**
     * Создаёт идентификатор из строки {@code namespace:path} или bare-path.
     *
     * @param value строка (не {@code null})
     * @return новый идентификатор
     * @throws IllegalArgumentException если значение {@code null} или невалидно
     */
    public static @NotNull SimpleIdentifier of(@NotNull String value) {
        if (value == null) {
            throw new IllegalArgumentException("Identifier is required");
        }
        int colon = value.indexOf(':');
        if (colon < 0) {
            return of(MINECRAFT, value);
        }
        if (colon != value.lastIndexOf(':') || colon == value.length() - 1) {
            throw new IllegalArgumentException("Invalid identifier: " + value);
        }
        return of(value.substring(0, colon), value.substring(colon + 1));
    }

    /**
     * Создаёт идентификатор в namespace minecraft.
     *
     * @param path path (не {@code null})
     * @return новый идентификатор {@code minecraft:path}
     * @throws IllegalArgumentException если path невалиден
     */
    public static @NotNull SimpleIdentifier mc(@NotNull String path) {
        return of(MINECRAFT, path);
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull String namespace() {
        return namespace;
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull String path() {
        return path;
    }

    /** {@inheritDoc} */
    @Override
    public @NotNull String toString() {
        return namespace.isEmpty() ? path : namespace + ":" + path;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Identifier)) {
            return false;
        }
        Identifier other = (Identifier) o;
        return matches(other);
    }

    @Override
    public int hashCode() {
        return Objects.hash(namespace, path);
    }
}
