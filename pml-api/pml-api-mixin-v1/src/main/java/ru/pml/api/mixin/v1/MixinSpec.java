package ru.pml.api.mixin.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Experimental;
import ru.pml.api.base.Identifier;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Описание миксина в универсальных именах — адаптер их перемапливает. */
@Experimental(since = "0.1.0")
public final class MixinSpec {

    private final @NotNull Identifier id;
    private final @NotNull String targetClass;
    private final @NotNull String mixinClass;
    private final @NotNull Map<String, String> options;

    private MixinSpec(Builder b) {
        this.id = b.id;
        this.targetClass = b.targetClass;
        this.mixinClass = b.mixinClass;
        this.options = Collections.unmodifiableMap(new LinkedHashMap<String, String>(b.options));
    }

    /** @return id спецификации (не {@code null}) */
    public @NotNull Identifier id() {
        return id;
    }

    /** @return целевой класс (не {@code null}) */
    public @NotNull String targetClass() {
        return targetClass;
    }

    /** @return класс mixin (не {@code null}) */
    public @NotNull String mixinClass() {
        return mixinClass;
    }

    /** @return опции (не {@code null}, immutable) */
    public @NotNull Map<String, String> options() {
        return options;
    }

    /**
     * Создаёт builder.
     *
     * @param id id спецификации (не {@code null})
     * @return builder
     */
    public static @NotNull Builder builder(@NotNull Identifier id) {
        return new Builder(id);
    }

    /** Builder для {@link MixinSpec}. */
    public static final class Builder {
        private final Identifier id;
        private String targetClass;
        private String mixinClass;
        private final Map<String, String> options = new LinkedHashMap<String, String>();

        private Builder(@NotNull Identifier id) {
            if (id == null) {
                throw new IllegalArgumentException("id is required");
            }
            this.id = id;
        }

        /** @param universalName целевой класс @return этот builder */
        public @NotNull Builder target(@NotNull String universalName) {
            this.targetClass = universalName;
            return this;
        }

        /** @param className класс mixin @return этот builder */
        public @NotNull Builder mixin(@NotNull String className) {
            this.mixinClass = className;
            return this;
        }

        /** @param key ключ @param value значение @return этот builder */
        public @NotNull Builder option(@NotNull String key, @NotNull String value) {
            if (key == null || key.trim().isEmpty()) {
                throw new IllegalArgumentException("option key is required");
            }
            if (value == null) {
                throw new IllegalArgumentException("option value is required: " + key);
            }
            // Повторный ключ — ошибка, а не тихое перезаписывание значения.
            if (this.options.containsKey(key)) {
                throw new IllegalArgumentException("duplicate option key: " + key);
            }
            this.options.put(key, value);
            return this;
        }

        /** @return собранная спецификация */
        public @NotNull MixinSpec build() {
            if (targetClass == null || targetClass.trim().isEmpty()) {
                throw new IllegalStateException("MixinSpec needs non-empty target class: " + id);
            }
            if (mixinClass == null || mixinClass.trim().isEmpty()) {
                throw new IllegalStateException("MixinSpec needs non-empty mixin class: " + id);
            }
            return new MixinSpec(this);
        }
    }
}
