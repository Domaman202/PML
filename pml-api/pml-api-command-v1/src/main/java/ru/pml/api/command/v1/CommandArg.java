package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Метаданные позиционного аргумента команды: имя, тип, парсинг и подсказки.
 */
public final class CommandArg {

    /**
     * Тип аргумента команды.
     */
    public enum Type {
        /** Одно слово (без пробелов). */
        WORD("слово"),
        /** Строка (одно слово; алиас {@link #WORD}). */
        STRING("строка"),
        /** Целое число ({@code int}). */
        INT("целое число"),
        /** Целое число ({@code long}). */
        LONG("длинное целое"),
        /** Логическое значение ({@code true/false}). */
        BOOL("true/false"),
        /** Жадная строка: забирает все оставшиеся токены. */
        GREEDY_STRING("строка...");

        private final String displayName;

        Type(String displayName) {
            this.displayName = displayName;
        }

        /** @return человекочитаемое имя типа для сообщений об ошибках */
        public @NotNull String displayName() {
            return displayName;
        }
    }

    /**
     * Результат парсинга аргумента.
     */
    public static final class ParseResult {
        private final Object value;
        private final String error;

        private ParseResult(Object value, String error) {
            this.value = value;
            this.error = error;
        }

        public static @NotNull ParseResult ok(@Nullable Object value) {
            return new ParseResult(value, null);
        }

        public static @NotNull ParseResult error(@NotNull String error) {
            return new ParseResult(null, error);
        }

        public boolean isSuccess() {
            return error == null;
        }

        public @Nullable Object value() {
            return value;
        }

        public @Nullable String error() {
            return error;
        }
    }

    private final String name;
    private final String description;
    private final boolean required;
    private final boolean greedy;
    private final Type type;
    private final SuggestionProvider suggestions;

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions) {
        this.name = name;
        this.description = description;
        this.required = required;
        this.greedy = greedy || type == Type.GREEDY_STRING;
        this.type = type == null ? Type.WORD : type;
        this.suggestions = suggestions;
    }

    /** Создаёт обязательный аргумент-слово. */
    public static @NotNull CommandArg of(@NotNull String name) {
        return new CommandArg(name, "", true, false, Type.WORD, null);
    }

    /** Создаёт необязательный аргумент-слово. */
    public static @NotNull CommandArg optional(@NotNull String name) {
        return new CommandArg(name, "", false, false, Type.WORD, null);
    }

    /** Создаёт обязательный жадный строковый аргумент (все оставшиеся токены). */
    public static @NotNull CommandArg greedy(@NotNull String name) {
        return new CommandArg(name, "", true, true, Type.GREEDY_STRING, null);
    }

    /** Создаёт обязательный аргумент-слово. */
    public static @NotNull CommandArg word(@NotNull String name) {
        return new CommandArg(name, "", true, false, Type.WORD, null);
    }

    /** Создаёт обязательный строковый аргумент (одно слово; алиас {@link #word(String)}). */
    public static @NotNull CommandArg string(@NotNull String name) {
        return new CommandArg(name, "", true, false, Type.STRING, null);
    }

    /** Создаёт обязательный целочисленный аргумент ({@code int}). */
    public static @NotNull CommandArg integer(@NotNull String name) {
        return new CommandArg(name, "", true, false, Type.INT, null);
    }

    /** Создаёт обязательный целочисленный аргумент ({@code long}). */
    public static @NotNull CommandArg longArg(@NotNull String name) {
        return new CommandArg(name, "", true, false, Type.LONG, null);
    }

    /** Создаёт обязательный логический аргумент ({@code true/false}). */
    public static @NotNull CommandArg bool(@NotNull String name) {
        return new CommandArg(name, "", true, false, Type.BOOL, null);
    }

    /** Создаёт обязательный жадный строковый аргумент (все оставшиеся токены). */
    public static @NotNull CommandArg greedyString(@NotNull String name) {
        return new CommandArg(name, "", true, true, Type.GREEDY_STRING, null);
    }

    /** Устанавливает описание аргумента. */
    public @NotNull CommandArg description(@NotNull String description) {
        return new CommandArg(name, description == null ? "" : description, required, greedy, type, suggestions);
    }

    /** Делает аргумент необязательным. */
    public @NotNull CommandArg optional() {
        return new CommandArg(name, description, false, greedy, type, suggestions);
    }

    /** Делает аргумент обязательным. */
    public @NotNull CommandArg required() {
        return new CommandArg(name, description, true, greedy, type, suggestions);
    }

    /**
     * Переключает режим greedy. Для обратной совместимости: при {@code true}
     * тип становится {@link Type#GREEDY_STRING}, при {@code false} greedy-тип сохраняется только если он был задан явно.
     */
    public @NotNull CommandArg greedy(boolean greedy) {
        Type nextType = this.type;
        if (greedy) nextType = Type.GREEDY_STRING;
        else if (nextType == Type.GREEDY_STRING) nextType = Type.STRING;
        return new CommandArg(name, description, required, greedy, nextType, suggestions);
    }

    /** Устанавливает провайдер подсказок. */
    public @NotNull CommandArg suggests(@Nullable SuggestionProvider suggestions) {
        return new CommandArg(name, description, required, greedy, type, suggestions);
    }

    /** @return имя аргумента */
    public @NotNull String name() { return name; }
    /** @return описание аргумента */
    public @NotNull String description() { return description; }
    /** @return {@code true}, если аргумент обязателен */
    public boolean isRequired() { return required; }
    /** @return {@code true}, если аргумент жадный (поглощает остаток строки) */
    public boolean isGreedy() { return greedy || type == Type.GREEDY_STRING; }
    /** @return тип аргумента */
    public @NotNull Type type() { return type; }
    /** @return провайдер подсказок (может быть {@code null}) */
    public @Nullable SuggestionProvider suggestions() { return suggestions; }

    /**
     * Парсит строковое значение аргумента согласно его типу.
     *
     * @param raw исходное строковое значение
     * @return результат парсинга
     */
    public @NotNull ParseResult parse(@Nullable String raw) {
        String value = raw == null ? "" : raw;
        switch (type) {
            case INT:
                try {
                    return ParseResult.ok(Integer.valueOf(value.trim()));
                } catch (NumberFormatException e) {
                    return ParseResult.error("ожидалось целое число (int)");
                }
            case LONG:
                try {
                    return ParseResult.ok(Long.valueOf(value.trim()));
                } catch (NumberFormatException e) {
                    return ParseResult.error("ожидалось целое число (long)");
                }
            case BOOL:
                String v = value.trim().toLowerCase(Locale.ROOT);
                if ("true".equals(v) || "1".equals(v) || "yes".equals(v) || "on".equals(v)) {
                    return ParseResult.ok(Boolean.TRUE);
                }
                if ("false".equals(v) || "0".equals(v) || "no".equals(v) || "off".equals(v)) {
                    return ParseResult.ok(Boolean.FALSE);
                }
                return ParseResult.error("ожидалось логическое значение (true/false)");
            case GREEDY_STRING:
            case STRING:
            case WORD:
            default:
                return ParseResult.ok(value);
        }
    }

    /**
     * Возвращает подсказки для аргумента. Для {@code BOOL} при отсутствии кастомного провайдера
     * возвращает {@code true/false}.
     */
    public @NotNull List<String> suggest(@NotNull CommandContext context) {
        if (suggestions != null) {
            List<String> result = suggestions.suggest(context);
            return result == null ? Collections.<String>emptyList() : result;
        }
        if (type == Type.BOOL) {
            return Arrays.asList("true", "false");
        }
        return Collections.emptyList();
    }

    /** @return токен использования для справки */
    public @NotNull String usageToken() {
        String n = name == null ? "arg" : name;
        if (isGreedy()) return required ? "<" + n + "...>" : "[" + n + "...]";
        return required ? "<" + n + ">" : "[" + n + "]";
    }
}
