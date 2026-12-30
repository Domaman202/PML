package ru.pml.api.data.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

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
     * @throws Exception если кодирование невозможно
     */
    @NotNull DataElement encode(@NotNull T value) throws Exception;

    /**
     * Декодирует значение из переносимого элемента.
     *
     * @param element non-null data-элемент
     * @return non-null значение
     * @throws Exception если элемент несовместим с кодеком
     */
    @NotNull T decode(@NotNull DataElement element) throws Exception;

    /**
     * Неконтролируемая обёртка над {@link #encode(Object)}.
     *
     * @throws RuntimeException исходное RuntimeException или обёртка над checked исключением
     */
    default @NotNull DataElement encodeUnchecked(@NotNull T value) {
        try { return encode(value); }
        catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    /**
     * Неконтролируемая обёртка над {@link #decode(DataElement)}.
     *
     * @throws RuntimeException исходное RuntimeException или обёртка над checked исключением
     */
    default @NotNull T decodeUnchecked(@NotNull DataElement element) {
        try { return decode(element); }
        catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new RuntimeException(e); }
    }
}
