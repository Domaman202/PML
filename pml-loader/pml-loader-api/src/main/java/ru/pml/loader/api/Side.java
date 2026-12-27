package ru.pml.loader.api;

import ru.pml.api.base.Stable;

/** Среда, в которой запущен мод. */
@Stable
public enum Side {
    /** Клиентская сторона. */
    CLIENT,
    /** Серверная сторона. */
    SERVER;

    /**
     * @return {@code true}, если это клиент
     */
    public boolean isClient() {
        return this == CLIENT;
    }

    /**
     * @return {@code true}, если это сервер
     */
    public boolean isServer() {
        return this == SERVER;
    }
}
