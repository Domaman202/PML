package ru.pml.api.server.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.text.v1.Text;

import java.util.Objects;
import java.util.UUID;

/**
 * Аудитория игрока.
 */
public interface PlayerAudience extends Audience {

    /**
     * Уникальный идентификатор игрока.
     */
    @NotNull
    UUID uniqueId();

    /**
     * Имя игрока.
     */
    @Override
    @NotNull
    String name();

    /**
     * Отправляет title/subtitle. По умолчанию использует fallback в обычные сообщения.
     *
     * @param title        заголовок (не {@code null})
     * @param subtitle     подзаголовок (не {@code null})
     * @param fadeInTicks  время появления в тиках
     * @param stayTicks    время удержания в тиках
     * @param fadeOutTicks время исчезновения в тиках
     */
    default void sendTitle(@NotNull Text title, @NotNull Text subtitle, int fadeInTicks, int stayTicks, int fadeOutTicks) {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(subtitle, "subtitle");
        sendMessage(title);
        sendMessage(subtitle);
    }

    /**
     * Отключает игрока с указанной причиной. По умолчанию ничего не делает.
     *
     * @param reason причина (не {@code null})
     */
    default void kick(@NotNull Text reason) {
        Objects.requireNonNull(reason, "reason");
        // no-op
    }

    /**
     * Воспроизводит звук игроку. По умолчанию ничего не делает.
     *
     * @param key    namespaced id звука (например, {@code minecraft:entity.player.levelup})
     * @param volume громкость
     * @param pitch  высота тона
     */
    default void playSound(@NotNull String key, float volume, float pitch) {
        Objects.requireNonNull(key, "key");
        // no-op
    }

    /**
     * Текущая позиция игрока (если доступна).
     */
    default @NotNull java.util.Optional<Position> position() {
        return java.util.Optional.empty();
    }

    /**
     * Имя мира игрока (если доступно).
     */
    default @NotNull java.util.Optional<String> worldName() {
        return java.util.Optional.empty();
    }

    /**
     * Телепортирует игрока в указанную позицию.
     *
     * @return {@code true}, если телепорт инициирован/выполнен
     */
    default boolean teleport(@NotNull Position position) {
        Objects.requireNonNull(position, "position");
        return false;
    }

    /** Закрывает открытый инвентарь/GUI (если поддерживается). */
    default void closeInventory() {
        // no-op
    }

    /** @return {@code true}, если игрок является оператором. */
    default boolean isOperator() {
        return false;
    }

    /** Устанавливает статус оператора (если поддерживается платформой). */
    default void setOperator(boolean value) {
        // no-op
    }
}
