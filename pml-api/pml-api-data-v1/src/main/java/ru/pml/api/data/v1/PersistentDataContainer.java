package ru.pml.api.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;

import java.util.Optional;
import java.util.Set;

/**
 * Переносимый контейнер persistent data.
 *
 * <p>Реализации должны быть потокобезопасны для одиночных операций контейнера, если не указано иное.</p>
 */
@Stable
public interface PersistentDataContainer {
    /**
     * Читает значение по ключу.
     *
     * @return значение или {@link Optional#empty()} если ключ отсутствует/NULL
     * @throws RuntimeException если значение есть, но не может быть декодировано кодеком
     */
    <T> @NotNull Optional<T> get(@NotNull DataKey<T> key);

    /**
     * Записывает значение по ключу.
     *
     * @throws RuntimeException если значение не может быть закодировано кодеком
     */
    <T> void set(@NotNull DataKey<T> key, @NotNull T value);

    /** @return true если ключ присутствует (включая NULL-значение, если реализация его хранит). */
    boolean has(@NotNull Identifier keyId);

    /** Удаляет ключ (no-op если отсутствует). */
    void remove(@NotNull Identifier keyId);

    /** @return снимок множества ключей контейнера. */
    @NotNull Set<Identifier> keys();

    /**
     * Возвращает значение или fallback.
     */
    default <T> @NotNull T getOrDefault(@NotNull DataKey<T> key, @NotNull T fallback) {
        Optional<T> v = get(key);
        return v.isPresent() ? v.get() : fallback;
    }

    /**
     * @return снимок контейнера в виде переносимого MAP-элемента.
     */
    @NotNull DataElement snapshot();

    /**
     * Загружает/заменяет содержимое из snapshot (ожидается MAP; иначе реализация может очистить контейнер).
     */
    void load(@NotNull DataElement snapshot);
}
