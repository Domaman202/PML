package ru.pml.core.mixin.v1;

import org.jetbrains.annotations.NotNull;

/** Итог попытки зарегистрировать mixin-конфиги из `pml.mod.json`. */
public final class MixinDiscoveryResult {

    /** Статус регистрации mixin-конфигов. */
    public enum Status {
        /**
         * Mixin-библиотеки нет: модинг-платформа без Mixin или плагиновая
         * платформа без подключённого агента. Это не ошибка.
         */
        UNSUPPORTED,
        /** Моды не объявили ни одного конфига. */
        NO_CONFIGS,
        /** Все конфиги зарегистрированы. */
        REGISTERED,
        /** Часть конфигов зарегистрировать не удалось. */
        PARTIAL,
        /** Регистрация не удалась полностью. */
        FAILED
    }

    private final @NotNull Status status;
    private final int registered;
    private final int total;
    private final @NotNull String detail;

    /**
     * Создаёт результат.
     *
     * @param status статус
     * @param registered сколько зарегистрировано
     * @param total сколько всего
     * @param detail деталь/ошибка (может быть {@code null})
     */
    public MixinDiscoveryResult(@NotNull Status status, int registered, int total, String detail) {
        this.status = status;
        this.registered = registered;
        this.total = total;
        this.detail = detail == null ? "" : detail;
    }

    /** @return статус */
    public @NotNull Status status() {
        return status;
    }

    /** @return количество зарегистрированных конфигов */
    public int registered() {
        return registered;
    }

    /** @return общее количество конфигов */
    public int total() {
        return total;
    }

    /** @return деталь (не {@code null}, может быть пустой) */
    public @NotNull String detail() {
        return detail;
    }

    /** @return {@code true}, если результат считается успешным */
    public boolean ok() {
        return status == Status.REGISTERED || status == Status.NO_CONFIGS;
    }

    @Override
    public @NotNull String toString() {
        return "MixinDiscovery{" + status + ", " + registered + "/" + total
                + (detail.isEmpty() ? "" : ", " + detail) + '}';
    }
}
