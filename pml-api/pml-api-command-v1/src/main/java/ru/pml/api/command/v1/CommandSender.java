package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.UUID;

/**
 * Платформенно-независимый отправитель команды.
 */
@Stable
public interface CommandSender {

    /** @return имя отправителя (никогда не {@code null}) */
    @NotNull String name();

    /** Отправляет этому отправителю обычное текстовое сообщение. */
    void sendMessage(@NotNull String message);

    /** Отправляет этому отправителю текстовый компонент. */
    default void sendMessage(@NotNull Text message) {
        sendMessage(message == null ? "" : message.toPlain());
    }

    /**
     * Проверяет право доступа.
     *
     * @param permission узел права доступа (может быть {@code null}/пустым = разрешено)
     * @return {@code true}, если доступ разрешён
     */
    boolean hasPermission(@Nullable String permission);

    /** @return {@code true} для консольного/серверного отправителя */
    boolean isConsole();

    /** @return {@code true} для отправителя-игрока */
    default boolean isPlayer() {
        return !isConsole();
    }

    /** @return UUID отправителя, если есть (например, у игрока), иначе {@code null} */
    default @Nullable UUID uniqueId() {
        return null;
    }

    /** @return отображаемое имя отправителя (по умолчанию совпадает с {@link #name()}) */
    default @NotNull String displayName() {
        return name();
    }

    /** @return нативный платформенный объект, если есть */
    default @Nullable Object nativeHandle() {
        return null;
    }
}
