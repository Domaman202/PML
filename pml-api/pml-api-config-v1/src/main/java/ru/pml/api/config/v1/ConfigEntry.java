package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

/** Одно объявление ключа: тип, значение по умолчанию и комментарий. */
@Stable
public interface ConfigEntry {

    /** @return ключ (не {@code null}) */
    @NotNull
    String key();

    /** @return тип значения (не {@code null}) */
    @NotNull
    Class<?> type();

    /** @return значение по умолчанию (может быть {@code null}) */
    @Nullable
    Object defaultValue();

    /** @return комментарий (не {@code null}, может быть пустым) */
    @NotNull
    String comment();
}
