package ru.pml.api.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

import java.io.IOException;

/**
 * Кодек переносимого значения в/из {@link DataElement}.
 *
 * @param <T> тип значения
 */
@Stable
public interface DataCodec<T> {
    /**
     * Кодирует значение в переносимый элемент.
     *
     * @param value non-null значение
     * @return non-null data-элемент
     * @throws IOException если кодирование невозможно
     */
    @NotNull DataElement encode(@NotNull T value) throws IOException;

    /**
     * Декодирует значение из переносимого элемента.
     *
     * @param element non-null data-элемент
     * @return non-null значение
     * @throws IOException если элемент несовместим с кодеком
     */
    @NotNull T decode(@NotNull DataElement element) throws IOException;

}
