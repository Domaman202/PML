package ru.pml.api.base;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Идентификатор ресурса: {@code namespace:path}. Контракт без зависимостей
 * от Minecraft — адаптер может реализовать его напрямую на своём
 * {@code net.minecraft.util.Identifier} через mixin и передавать в PML без
 * конвертации.
 *
 * <p>Сравнение реализаций идёт через {@link #matches(Identifier)} и поля,
 * а не через {@code equals}: нативный MC-объект и наша реализация — разные
 * классы с разными {@code equals}.</p>
 */
@Stable
public interface Identifier {

    /** Пространство имён по умолчанию, как в Minecraft. */
    @NotNull
    String MINECRAFT = "minecraft";

    /**
     * Возвращает namespace идентификатора.
     *
     * @return namespace (не {@code null})
     */
    @NotNull
    String namespace();

    /**
     * Возвращает path идентификатора.
     *
     * @return path (не {@code null})
     */
    @NotNull
    String path();

    /**
     * Проверяет, является ли идентификатор пустым sentinel-значением.
     *
     * @return {@code true}, если namespace и path пустые
     */
    default boolean isEmpty() {
        return namespace().isEmpty() && path().isEmpty();
    }

    /**
     * Кросс-реализационное сравнение по {@code namespace:path}.
     *
     * @param other другой идентификатор (может быть {@code null})
     * @return {@code true}, если идентификаторы совпадают
     */
    default boolean matches(@Nullable Identifier other) {
        return other != null && namespace().equals(other.namespace())
                && path().equals(other.path());
    }

    /**
     * Сравнение с канонической строкой {@code namespace:path} (или bare-path = minecraft).
     *
     * @param value строковое представление (может быть {@code null})
     * @return {@code true}, если значение соответствует этому идентификатору
     */
    default boolean matches(@Nullable String value) {
        if (value == null) return false;
        if (toString().equals(value)) return true;
        // «Голый» путь использует пространство имён minecraft — то же правило, что в Identifier.of(String).
        return value.indexOf(':') < 0 && (MINECRAFT + ":" + value).equals(toString());
    }

    /**
     * Сравнивает идентификаторы в порядке namespace, затем path.
     *
     * @param other другой идентификатор (может быть {@code null})
     * @return отрицательное/ноль/положительное значение как в {@link Comparable#compareTo(Object)}
     */
    default int compare(@Nullable Identifier other) {
        if (other == null) {
            return 1; // a defined identifier sorts after a missing one
        }
        int byNamespace = namespace().compareTo(other.namespace());
        return byNamespace != 0 ? byNamespace : path().compareTo(other.path());
    }

    /**
     * Возвращает каноническую строковую форму.
     *
     * @return строка формата {@code namespace:path} (или {@code path} для пустого namespace)
     */
    @Override
    @NotNull
    String toString();

    /**
     * Создаёт идентификатор из namespace и path.
     *
     * @param namespace namespace (не {@code null})
     * @param path path (не {@code null})
     * @return новый идентификатор
     * @throws IllegalArgumentException если значения невалидны
     */
    static @NotNull Identifier of(@NotNull String namespace, @NotNull String path) {
        return Identifiers.of(namespace, path);
    }

    /**
     * Создаёт идентификатор из строки {@code namespace:path} или bare-path.
     *
     * @param value строка (не {@code null})
     * @return новый идентификатор
     * @throws IllegalArgumentException если значение невалидно
     */
    static @NotNull Identifier of(@NotNull String value) {
        return Identifiers.of(value);
    }

    /**
     * Создаёт идентификатор в namespace minecraft.
     *
     * @param path path (не {@code null})
     * @return новый идентификатор {@code minecraft:path}
     * @throws IllegalArgumentException если path невалиден
     */
    static @NotNull Identifier mc(@NotNull String path) {
        return Identifiers.mc(path);
    }

    /**
     * Возвращает пустой sentinel-идентификатор.
     *
     * @return пустой идентификатор (не {@code null})
     */
    static @NotNull Identifier empty() {
        return Identifiers.empty();
    }
}
