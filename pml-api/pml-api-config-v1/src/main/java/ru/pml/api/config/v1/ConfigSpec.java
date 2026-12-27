package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

import java.util.Map;

/** Спецификация конфига: какие ключи должны существовать и с какими дефолтами. */
@Stable
public interface ConfigSpec {

    /**
     * @return записи спецификации (не {@code null}, immutable)
     */
    @NotNull
    Map<String, ConfigEntry> entries();

    /**
     * @param key ключ (не {@code null})
     * @return запись или {@code null}, если ключ не объявлен
     */
    @Nullable
    ConfigEntry entry(@NotNull String key);

    /** Создаёт спецификацию из записей. */
    static @NotNull ConfigSpec of(@NotNull ConfigEntry... entries) {
        return SimpleConfigSpec.of(entries);
    }

    /** @return builder для сборки спецификации. */
    static @NotNull SimpleConfigSpec.Builder builder() {
        return SimpleConfigSpec.builder();
    }
}
