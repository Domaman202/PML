package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;

import java.util.Collection;
import java.util.Optional;

/** Рантайм-доступ к загруженным модам: можно проверить, есть ли соседний мод. */
@Stable
@AnyThread
public interface ModRegistry {

    /**
     * Получает обязательный сервис реестра модов.
     *
     * @param ctx контекст платформы (не {@code null})
     * @return реестр модов (не {@code null})
     */
    static @NotNull ModRegistry of(@NotNull PlatformContext ctx) {
        return ctx.service(ModRegistry.class);
    }

    /** Сервиса может не быть на этой платформе. */
    static @NotNull Optional<ModRegistry> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(ModRegistry.class);
    }

    /**
     * Ищет мод по id.
     *
     * @param id id мода (не {@code null})
     * @return контейнер или {@link Optional#empty()}
     */
    @NotNull Optional<ModContainer> find(@NotNull String id);

    /**
     * Проверяет, загружен ли мод.
     *
     * @param id id мода (не {@code null})
     * @return {@code true}, если мод загружен
     */
    boolean isLoaded(@NotNull String id);

    /** Версия мода или пустая строка, если его нет. */
    @NotNull String version(@NotNull String id);

    /**
     * @return все загруженные моды (не {@code null})
     */
    @NotNull Collection<ModContainer> all();
}
