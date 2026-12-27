package ru.pml.loader.api.meta;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Аналог `client` / `server` / `*` из fabric.mod.json. */
public enum Environment {
    CLIENT("client"),
    SERVER("server"),
    UNIVERSAL("*");

    private final String json;

    Environment(String json) {
        this.json = json;
    }

    /** @return json-имя окружения */
    public @NotNull String json() {
        return json;
    }

    /** Парсит значение из pml.mod.json. @param value json-значение (может быть {@code null}) @return окружение (не {@code null}) @throws IllegalArgumentException если значение неизвестно */
    public static @NotNull Environment fromJson(@Nullable String value) {
        if (value == null) {
            return UNIVERSAL;
        }
        if ("client".equalsIgnoreCase(value)) {
            return CLIENT;
        }
        if ("server".equalsIgnoreCase(value)) {
            return SERVER;
        }
        if ("*".equals(value) || "universal".equalsIgnoreCase(value)) {
            return UNIVERSAL;
        }
        throw new IllegalArgumentException("Unknown pml.mod.json environment: " + value);
    }
}
