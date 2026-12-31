package ru.pml.api.entity.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.AnyThread;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.api.server.v1.Position;
import ru.pml.api.text.v1.Text;

import java.util.Optional;
import java.util.UUID;

/**
 * Переносимое представление сущности.
 *
 * <p>Это обёртка над платформенной сущностью (handle доступен через {@link #handle()}).
 * Реализации должны быть безопасны к вызову с любого потока на уровне API;
 * фактический доступ к платформенному состоянию выполняется адаптером в безопасном контексте.</p>
 */
@Stable
public interface Entity {
    /** @return UUID сущности. */
    @AnyThread
    @NotNull UUID uniqueId();

    /** @return отображаемое/техническое имя сущности. */
    @AnyThread
    @NotNull String name();

    /** @return тип сущности (например minecraft:player). */
    @AnyThread
    @NotNull Identifier typeId();

    /** @return текущая позиция, если доступна. */
    @AnyThread
    @NotNull Optional<Position> position();

    /** @return id мира, если доступен. */
    @AnyThread
    @NotNull Optional<Identifier> worldId();

    /** Телепортирует сущность. @return true если операция инициирована/выполнена. */
    @AnyThread
    boolean teleport(@NotNull Position position);

    /** @return true если сущность всё ещё валидна/жива в мире (best-effort). */
    @AnyThread
    boolean isValid();

    /** Удаляет сущность (если поддерживается). */
    @AnyThread
    void remove();

    /** @return нативный handle платформы. */
    @AnyThread
    @NotNull Object handle();

    /** @return отображаемое имя как {@link Text}. */
    @AnyThread
    default @NotNull Text displayName() {
        return Text.of(name());
    }
}
