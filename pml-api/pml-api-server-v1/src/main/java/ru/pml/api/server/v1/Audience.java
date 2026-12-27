package ru.pml.api.server.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.text.v1.Text;

import java.util.Objects;

/**
 * Универсальный получатель сообщений (консоль, игрок, и т.п.).
 */
public interface Audience {

    /**
     * Отображаемое имя аудитории.
     */
    @NotNull
    String name();

    /**
     * Отправляет сообщение в виде простого текста.
     *
     * @param message сообщение (не {@code null})
     */
    void sendMessage(@NotNull String message);

    /**
     * Отправляет компонент текста. По умолчанию использует plain-text fallback.
     *
     * @param message сообщение (не {@code null})
     */
    default void sendMessage(@NotNull Text message) {
        Objects.requireNonNull(message, "message");
        sendMessage(message.toPlain());
    }

    /**
     * Отправляет сообщение в action bar. По умолчанию использует fallback в обычное сообщение.
     *
     * @param message сообщение (не {@code null})
     */
    default void sendActionBar(@NotNull Text message) {
        Objects.requireNonNull(message, "message");
        sendMessage(message);
    }

    /**
     * Отправляет сообщение в action bar.
     *
     * @param message сообщение (не {@code null})
     */
    default void sendActionBar(@NotNull String message) {
        Objects.requireNonNull(message, "message");
        sendActionBar(Text.literal(message));
    }

    /**
     * Очищает текущий title/subtitle у аудитории. По умолчанию ничего не делает.
     */
    default void clearTitle() {
        // no-op
    }

    /**
     * Платформенный объект-источник (если доступен).
     */
    default @Nullable Object handle() {
        return null;
    }
}
