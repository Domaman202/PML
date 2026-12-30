package ru.pml.api.data.v1;

import ru.pml.api.base.Stable;

/**
 * Тип переносимого data-элемента {@link DataElement}.
 */
@Stable
public enum DataType {
    /** Отсутствующее/пустое значение. */
    NULL,
    /** Строка. */
    STRING,
    /** Логическое значение. */
    BOOLEAN,
    /** 32-bit целое. */
    INT,
    /** 64-bit целое. */
    LONG,
    /** 32-bit число с плавающей точкой. */
    FLOAT,
    /** 64-bit число с плавающей точкой. */
    DOUBLE,
    /** Массив байт. */
    BYTES,
    /** Упорядоченный список элементов. */
    LIST,
    /** Объект (map) строковых ключей к элементам. */
    MAP
}
