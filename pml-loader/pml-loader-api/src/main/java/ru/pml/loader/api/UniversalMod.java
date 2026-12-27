package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.GameThread;
import ru.pml.api.base.Stable;

/**
 * Entrypoint мода. Класс из секции `entrypoints` файла `pml.mod.json`
 * реализует этот интерфейс и имеет публичный конструктор без аргументов.
 *
 * <p>Все колбэки идут на игровом потоке; на Folia адаптер вызывать их на
 * main-потоке владеющего региона.</p>
 */
@Stable
public interface UniversalMod {

    /**
     * Вызывается при инициализации мода.
     *
     * @param ctx контекст платформы (не {@code null})
     */
    @GameThread
    void onInit(@NotNull PlatformContext ctx);

    /**
     * Вызывается при старте серверной стороны.
     *
     * @param ctx контекст платформы (не {@code null})
     */
    @GameThread
    default void onServerStart(@NotNull PlatformContext ctx) {
    }

    /**
     * Вызывается при старте клиентской стороны.
     *
     * @param ctx контекст платформы (не {@code null})
     */
    @GameThread
    default void onClientStart(@NotNull PlatformContext ctx) {
    }

    /**
     * Мягкая перезагрузка во время игры: вызывается на уже загруженных экземплярах
     * модов без пересоздания классов/класслоадера. По умолчанию ничего не делает.
     *
     * @param ctx контекст платформы (не {@code null})
     */
    @GameThread
    default void onReload(@NotNull PlatformContext ctx) {
    }

    /**
     * Вызывается при остановке/выгрузке мода.
     */
    @GameThread
    default void onShutdown() {
    }
}
