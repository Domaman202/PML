package ru.pml.core.json;

import org.jetbrains.annotations.NotNull;
import ru.pml.loader.api.UniversalMod;

/**
 * Создаёт entrypoint мода по имени класса из {@code pml.mod.json}.
 * <p>
 * Контракт формата модов: метаданные задают FQN класса, у которого должен быть публичный
 * конструктор без аргументов.
 * </p>
 */
public final class ModEntrypointLoader {

    private ModEntrypointLoader() {
    }

    /**
     * Загружает и инстанцирует entrypoint мода.
     *
     * @param className полное имя класса (не {@code null})
     * @param loader classloader (не {@code null})
     * @return экземпляр мода (не {@code null})
     * @throws IllegalArgumentException если класс не реализует {@link UniversalMod}
     * @throws IllegalStateException если инстанцирование не удалось
     */
    public static @NotNull UniversalMod load(@NotNull String className, @NotNull ClassLoader loader) {
        try {
            Class<?> type = Class.forName(className, true, loader);
            if (!UniversalMod.class.isAssignableFrom(type)) {
                throw new IllegalArgumentException(className + " does not implement UniversalMod");
            }
            return (UniversalMod) type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to instantiate mod entrypoint " + className, e);
        }
    }
}
