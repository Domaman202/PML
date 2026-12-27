package ru.pml.api.server.v1;

import org.jetbrains.annotations.NotNull;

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
}
