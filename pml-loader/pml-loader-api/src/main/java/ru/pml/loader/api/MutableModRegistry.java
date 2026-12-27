package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;

/** Инициализация реестра — только для адаптеров и загрузчика. */
public interface MutableModRegistry extends ModRegistry {

    /**
     * Получает обязательный изменяемый реестр модов.
     *
     * @param ctx контекст платформы (не {@code null})
     * @return реестр модов (не {@code null})
     */
    static @NotNull MutableModRegistry of(@NotNull PlatformContext ctx) {
        return ctx.service(MutableModRegistry.class);
    }

    /** Обычно сервис ставит загрузчик, но адаптер может подменить его своим. */
    static @NotNull Optional<MutableModRegistry> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(MutableModRegistry.class);
    }

    /**
     * Регистрирует найденные/разрешённые моды.
     *
     * @param mods коллекция модов (не {@code null})
     */
    void install(@NotNull Collection<ModContainer> mods);

    /** Удаляет все зарегистрированные моды (для перезагрузки). */
    void clear();
}
