package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.version.McVersion;

import java.util.Optional;
import java.util.Set;

/**
 * Контекст загрузчика. Фичевые сервисы (EventBus, ConfigFactory, Scheduler…)
 * получаются через {@link #service(Class)} — так base-слой не зависит от них.
 */
@Stable
public interface PlatformContext {

    /**
     * Возвращает строковый идентификатор платформы.
     *
     * @return id платформы (не {@code null})
     */
    @NotNull
    String platform();

    /** {@link #platform()} как типизированное значение. */
    default @NotNull Platform platformKind() {
        return Platform.from(platform());
    }

    /** Версия Minecraft с epoch-семантикой. */
    default @NotNull McVersion mcVersionValue() {
        return McVersion.ofLenient(mcVersion());
    }

    /**
     * Возвращает строковую версию Minecraft.
     *
     * @return версия Minecraft (не {@code null}, может быть {@code "unknown"})
     */
    @NotNull
    String mcVersion();

    /**
     * Возвращает сторону выполнения.
     *
     * @return сторона (не {@code null})
     */
    @NotNull
    Side side();

    /**
     * Возвращает возможности платформы.
     *
     * @return capabilities (не {@code null})
     */
    @NotNull
    Capabilities capabilities();

    /**
     * Возвращает обязательный сервис.
     *
     * @param type тип сервиса (не {@code null})
     * @param <T> тип сервиса
     * @return зарегистрированный сервис (не {@code null})
     * @throws ServiceMissingException если сервис не зарегистрирован
     */
    @AnyThread
    <T> @NotNull T service(@NotNull Class<T> type);

    /**
     * Возвращает опциональный сервис.
     *
     * @param type тип сервиса (не {@code null})
     * @param <T> тип сервиса
     * @return сервис или {@link Optional#empty()} (не {@code null})
     */
    @AnyThread
    <T> @NotNull Optional<T> optionalService(@NotNull Class<T> type);

    /** Все зарегистрированные типы сервисов — для диагностики и деградации. */
    @AnyThread
    @NotNull
    Set<Class<?>> services();

    /** Нативный объект платформы, только для адаптеров и крайних случаев. */
    @Nullable
    Object nativeHandle();
}
