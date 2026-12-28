package ru.pml.api.network.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/**
 * Типизированный обработчик входящих сообщений канала.
 *
 * @param <T> тип payload
 */
@Stable
@FunctionalInterface
public interface TypedNetworkHandler<T> {

    /**
     * Вызывается при получении сообщения.
     *
     * @param message входящее сообщение (не {@code null})
     * @param payload декодированный payload (не {@code null})
     * @throws Exception при ошибке обработки
     */
    void onMessage(@NotNull NetworkMessage message, @NotNull T payload) throws Exception;
}
