package ru.pml.api.base;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.util.Objects;

/** Фабрика/конвертер эталонных идентификаторов; адаптер подменяет создание в своём слое. */
@Stable
public final class Identifiers {

    /** Инициализируется адаптером: (Identifier) -> native Identifier. */
    private static volatile MethodHandle TO_NATIVE;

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

    /** Инициализирует нативный конвертер (вызывается адаптером). */
    public static void initToNative(@NotNull Class<?> nativeType, @NotNull MethodHandle mh) {
        Objects.requireNonNull(nativeType, "nativeType");
        Objects.requireNonNull(mh, "mh");
        TO_NATIVE = mh.asType(MethodType.methodType(nativeType, Identifier.class));
    }

    /**
     * Конвертирует PML Identifier в нативный идентификатор платформы.
     * Адаптер должен заранее вызвать {@link #initToNative(MethodHandle)}.
     */
    @SuppressWarnings("unchecked")
    public static <T> @NotNull T toNative(@NotNull Identifier id) {
        Objects.requireNonNull(id, "id");
        MethodHandle mh = TO_NATIVE;
        if (mh == null) throw new IllegalStateException("Identifiers.toNative is not initialized by adapter");
        try {
            Object out = mh.invoke(id);
            if (out == null) throw new IllegalArgumentException("Native identifier converter returned null for: " + id);
            return (T) out;
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new RuntimeException("Failed to convert identifier to native: " + id, t);
        }
    }

    /**
     * Конвертирует нативный идентификатор платформы в PML Identifier.
     * Если объект уже реализует {@link Identifier}, возвращает его без аллокаций/парсинга.
     */
    public static @NotNull Identifier fromNative(@NotNull Object nativeId) {
        Objects.requireNonNull(nativeId, "nativeId");
        if (nativeId instanceof Identifier) return (Identifier) nativeId;
        return of(String.valueOf(nativeId));
    }
}
