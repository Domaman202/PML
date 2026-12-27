package ru.pml.api.base;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Фабрика эталонных идентификаторов; адаптер подменяет создание в своём слое. */
@Stable
public final class Identifiers {

    private Identifiers() {
    }

    /**
     * Возвращает пустой sentinel-идентификатор.
     *
     * @return пустой идентификатор (не {@code null})
     */
    public static @NotNull Identifier empty() {
        return SimpleIdentifier.EMPTY;
    }

    /**
     * Создаёт идентификатор из namespace и path.
     *
     * @param namespace namespace (не {@code null})
     * @param path path (не {@code null})
     * @return новый идентификатор
     * @throws IllegalArgumentException если значения невалидны
     */
    public static @NotNull Identifier of(@NotNull String namespace, @NotNull String path) {
        return SimpleIdentifier.of(namespace, path);
    }

    /**
     * Создаёт идентификатор из строки. Пустая/нулевая строка возвращает {@link #empty()}.
     *
     * @param value строка (может быть {@code null} или пустой)
     * @return идентификатор (не {@code null})
     * @throws IllegalArgumentException если непустое значение невалидно
     */
    public static @NotNull Identifier of(@Nullable String value) {
        if (value == null || value.isEmpty()) {
            return empty();
        }
        return SimpleIdentifier.of(value);
    }

    /**
     * Создаёт идентификатор в namespace minecraft.
     *
     * @param path path (не {@code null})
     * @return новый идентификатор {@code minecraft:path}
     * @throws IllegalArgumentException если path невалиден
     */
    public static @NotNull Identifier mc(@NotNull String path) {
        return SimpleIdentifier.mc(path);
    }
}
