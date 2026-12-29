package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Структурированная ошибка команды (код + локализуемое сообщение). */
public final class CommandError {
    private final String code;
    private final String messageKey;
    private final String fallback;
    private final Map<String, String> args;

    public CommandError(@NotNull String code, @NotNull String messageKey, @NotNull String fallback, @NotNull Map<String, String> args) {
        this.code = code == null ? "command.error" : code;
        this.messageKey = messageKey == null ? this.code : messageKey;
        this.fallback = fallback == null ? "" : fallback;
        this.args = args == null ? Collections.<String,String>emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<String,String>(args));
    }

    public static @NotNull CommandError of(@NotNull String code, @NotNull String fallback) {
        return new CommandError(code, code, fallback, Collections.<String,String>emptyMap());
    }

    public static @NotNull CommandError of(@NotNull String code, @NotNull String fallback, @NotNull Map<String,String> args) {
        return new CommandError(code, code, fallback, args);
    }

    public @NotNull String code() { return code; }
    public @NotNull String messageKey() { return messageKey; }
    /** Локализованное/дефолтное сообщение (fallback). */
    public @NotNull String message() { return fallback; }
    public @NotNull Map<String, String> args() { return args; }
    @Override public String toString() { return "[" + code + "] " + fallback; }
}
