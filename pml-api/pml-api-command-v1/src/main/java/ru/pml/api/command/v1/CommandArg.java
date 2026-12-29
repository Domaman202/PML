package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Метаданные позиционного аргумента команды: имя, тип, парсинг и подсказки.
 */
public final class CommandArg<T> {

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
        /** Дробное число ({@code double}). */
        DOUBLE("дробное число"),
        /** Логическое значение ({@code true/false}). */
        BOOL("true/false"),
        /** UUID ({@link java.util.UUID}). */
        UUID("uuid"),
        /** Строка из фиксированного набора вариантов. */
        CHOICE("вариант"),
        /** Онлайн-игрок. */
        PLAYER("игрок"),
        /** Мир/измерение. */
        WORLD("мир"),
        /** Идентификатор ресурса (например minecraft:diamond). */
        RESOURCE_ID("id"),
        /** Позиция (x y z или ~ ~ ~ как единый/первый токен-подсказка). */
        POSITION("позиция"),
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
    private final List<String> choices;
    private final Function<T, String> validator;
    private final String permission;
    private final ru.pml.api.permission.v1.PermissionDefault permissionDefault;
    private final boolean playerOnly;
    private final boolean consoleOnly;

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions, List<String> choices) {
        this(name, description, required, greedy, type, suggestions, choices, null, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false);
    }

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions, List<String> choices, Function<T, String> validator) {
        this(name, description, required, greedy, type, suggestions, choices, validator, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false);
    }

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions, List<String> choices,
                       Function<T, String> validator, String permission, ru.pml.api.permission.v1.PermissionDefault permissionDefault, boolean playerOnly, boolean consoleOnly) {
        this.name = name;
        this.description = description;
        this.required = required;
        this.greedy = greedy || type == Type.GREEDY_STRING;
        this.type = type == null ? Type.WORD : type;
        this.suggestions = suggestions;
        if (choices == null || choices.isEmpty()) {
            this.choices = Collections.emptyList();
        } else {
            this.choices = Collections.unmodifiableList(new ArrayList<String>(choices));
        }
        this.validator = validator;
        this.permission = (permission == null || permission.trim().isEmpty()) ? null : permission.trim();
        this.permissionDefault = permissionDefault == null ? ru.pml.api.permission.v1.PermissionDefault.OP : permissionDefault;
        this.playerOnly = playerOnly;
        this.consoleOnly = consoleOnly;
    }

    /** Создаёт обязательный аргумент-слово. */
    public static @NotNull CommandArg<String> of(@NotNull String name) {
        return new CommandArg<String>(name, "", true, false, Type.WORD, null, null);
    }

    /** Создаёт необязательный аргумент-слово. */
    public static @NotNull CommandArg<String> optional(@NotNull String name) {
        return new CommandArg<String>(name, "", false, false, Type.WORD, null, null);
    }

    /** Создаёт обязательный жадный строковый аргумент (все оставшиеся токены). */
    public static @NotNull CommandArg<String> greedy(@NotNull String name) {
        return new CommandArg<String>(name, "", true, true, Type.GREEDY_STRING, null, null);
    }

    /** Создаёт обязательный аргумент-слово. */
    public static @NotNull CommandArg<String> word(@NotNull String name) {
        return new CommandArg<String>(name, "", true, false, Type.WORD, null, null);
    }

    /** Создаёт обязательный строковый аргумент (одно слово; алиас {@link #word(String)}). */
    public static @NotNull CommandArg<String> string(@NotNull String name) {
        return new CommandArg<String>(name, "", true, false, Type.STRING, null, null);
    }

    /** Создаёт обязательный целочисленный аргумент ({@code int}). */
    public static @NotNull CommandArg<Integer> integer(@NotNull String name) {
        return new CommandArg<Integer>(name, "", true, false, Type.INT, null, null);
    }

    /** Создаёт обязательный целочисленный аргумент ({@code long}). */
    public static @NotNull CommandArg<Long> longArg(@NotNull String name) {
        return new CommandArg<Long>(name, "", true, false, Type.LONG, null, null);
    }

    /** Создаёт обязательный аргумент с плавающей точкой ({@code double}). */
    public static @NotNull CommandArg<Double> doubleArg(@NotNull String name) {
        return new CommandArg<Double>(name, "", true, false, Type.DOUBLE, null, null);
    }

    /** Создаёт обязательный аргумент с плавающей точкой ({@code double}). */
    public static @NotNull CommandArg<Double> decimal(@NotNull String name) {
        return doubleArg(name);
    }

    /** Создаёт обязательный логический аргумент ({@code true/false}). */
    public static @NotNull CommandArg<Boolean> bool(@NotNull String name) {
        return new CommandArg<Boolean>(name, "", true, false, Type.BOOL, null, null);
    }

    /** Создаёт обязательный UUID-аргумент. */
    public static @NotNull CommandArg<java.util.UUID> uuid(@NotNull String name) {
        return new CommandArg<java.util.UUID>(name, "", true, false, Type.UUID, null, null);
    }

    /** Создаёт аргумент игрока (онлайн). */
    public static @NotNull CommandArg<String> player(@NotNull String name) {
        return new CommandArg<String>(name, "", true, false, Type.PLAYER, null, null);
    }

    /** Создаёт аргумент мира. */
    public static @NotNull CommandArg<String> world(@NotNull String name) {
        return new CommandArg<String>(name, "", true, false, Type.WORLD, null, null);
    }

    /**
     * Создаёт обязательный аргумент с фиксированным набором допустимых значений.
     * Значение проверяется без учёта регистра; при успешном парсинге возвращается канонический вариант из списка.
     */
    public static @NotNull CommandArg<String> choice(@NotNull String name, @NotNull List<String> choices) {
        return new CommandArg<String>(name, "", true, false, Type.CHOICE, null, choices);
    }

    /**
     * Создаёт обязательный аргумент с фиксированным набором допустимых значений.
     */
    public static @NotNull CommandArg<String> choice(@NotNull String name, String... choices) {
        return choice(name, choices == null ? Collections.<String>emptyList() : Arrays.asList(choices));
    }

    /** Создаёт обязательный жадный строковый аргумент (все оставшиеся токены). */
    public static @NotNull CommandArg<String> greedyString(@NotNull String name) {
        return new CommandArg<String>(name, "", true, true, Type.GREEDY_STRING, null, null);
    }

    /** Создаёт обязательный аргумент идентификатора ресурса (namespace:path). */
    public static @NotNull CommandArg<String> resourceId(@NotNull String name) {
        return new CommandArg<String>(name, "", true, false, Type.RESOURCE_ID, null, null);
    }

    /** Создаёт аргумент позиции (один токен; для контекстных подсказок координат). */
    public static @NotNull CommandArg<String> position(@NotNull String name) {
        return new CommandArg<String>(name, "", true, false, Type.POSITION, null, null);
    }

    /** Устанавливает описание аргумента. */
    public @NotNull CommandArg<T> description(@NotNull String description) {
        return new CommandArg<T>(name, description == null ? "" : description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly);
    }

    /** Делает аргумент необязательным. */
    public @NotNull CommandArg<T> optional() {
        return new CommandArg<T>(name, description, false, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly);
    }

    /** Делает аргумент обязательным. */
    public @NotNull CommandArg<T> required() {
        return new CommandArg<T>(name, description, true, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly);
    }

    /**
     * Переключает режим greedy. Для обратной совместимости: при {@code true}
     * тип становится {@link Type#GREEDY_STRING}, при {@code false} greedy-тип сохраняется только если он был задан явно.
     */
    public @NotNull CommandArg<T> greedy(boolean greedy) {
        Type nextType = this.type;
        if (greedy) nextType = Type.GREEDY_STRING;
        else if (nextType == Type.GREEDY_STRING) nextType = Type.STRING;
        return new CommandArg<T>(name, description, required, greedy, nextType, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly);
    }

    /** Устанавливает провайдер подсказок. */
    public @NotNull CommandArg<T> suggests(@Nullable SuggestionProvider suggestions) {
        return new CommandArg<T>(name, description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly);
    }

    /** Кастомный валидатор: вернуть null если ок, иначе текст ошибки. */
    public @NotNull CommandArg<T> validate(@Nullable Function<T, String> validator) {
        return new CommandArg<T>(name, description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly);
    }

    /** Требование права для использования/подсказки этого аргумента. */
    public @NotNull CommandArg<T> permission(@Nullable String permission) {
        return permission(permission, ru.pml.api.permission.v1.PermissionDefault.OP);
    }

    public @NotNull CommandArg<T> permission(@Nullable String permission, @NotNull ru.pml.api.permission.v1.PermissionDefault def) {
        return new CommandArg<T>(name, description, required, greedy, type, suggestions, choices, validator, permission, def, playerOnly, consoleOnly);
    }

    /** Аргумент доступен только игроку. */
    public @NotNull CommandArg<T> playerOnly() {
        return new CommandArg<T>(name, description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, true, false);
    }

    /** Аргумент доступен только консоли. */
    public @NotNull CommandArg<T> consoleOnly() {
        return new CommandArg<T>(name, description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, false, true);
    }

    public @Nullable String permission() { return permission; }
    public @NotNull ru.pml.api.permission.v1.PermissionDefault permissionDefault() { return permissionDefault; }
    public boolean isPlayerOnly() { return playerOnly; }
    public boolean isConsoleOnly() { return consoleOnly; }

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
    /** @return допустимые варианты для {@link Type#CHOICE} (может быть пустым) */
    public @NotNull List<String> choices() { return choices; }

    /**
     * Типизированное чтение значения из контекста по имени этого аргумента.
     */
    @SuppressWarnings("unchecked")
    public @Nullable T get(@NotNull CommandContext context) {
        Object v = context.get(name);
        if (v == null) return null;
        try { return (T) v; } catch (Throwable ignored) { return null; }
    }

    /**
     * Типизированное чтение значения из контекста с fallback.
     */
    @SuppressWarnings("unchecked")
    public @NotNull T getOrDefault(@NotNull CommandContext context, @NotNull T fallback) {
        Object v = context.get(name);
        if (v == null) return fallback;
        try { return (T) v; } catch (Throwable ignored) { return fallback; }
    }

    /**
     * Парсит строковое значение аргумента согласно его типу.
     *
     * @param raw исходное строковое значение
     * @return результат парсинга
     */
    public @NotNull ParseResult parse(@Nullable String raw) {
        ParseResult r = parseRaw(raw);
        if (r.isSuccess() && validator != null) {
            try {
                @SuppressWarnings("unchecked")
                String err = validator.apply((T) r.value());
                if (err != null && !err.trim().isEmpty()) return ParseResult.error(err);
            } catch (Throwable t) {
                String msg = t.getMessage();
                return ParseResult.error(msg == null || msg.trim().isEmpty() ? "значение не прошло проверку" : msg);
            }
        }
        return r;
    }

    private @NotNull ParseResult parseRaw(@Nullable String raw) {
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
            case DOUBLE:
                try {
                    return ParseResult.ok(Double.valueOf(value.trim()));
                } catch (NumberFormatException e) {
                    return ParseResult.error("ожидалось дробное число (double)");
                }
            case BOOL: {
                String v = value.trim().toLowerCase(Locale.ROOT);
                if ("true".equals(v) || "1".equals(v) || "yes".equals(v) || "on".equals(v)) {
                    return ParseResult.ok(Boolean.TRUE);
                }
                if ("false".equals(v) || "0".equals(v) || "no".equals(v) || "off".equals(v)) {
                    return ParseResult.ok(Boolean.FALSE);
                }
                return ParseResult.error("ожидалось логическое значение (true/false)");
            }
            case UUID:
                try {
                    return ParseResult.ok(java.util.UUID.fromString(value.trim()));
                } catch (IllegalArgumentException e) {
                    return ParseResult.error("ожидался UUID");
                }
            case CHOICE: {
                String v = value.trim();
                for (String choice : choices) {
                    if (choice != null && choice.equalsIgnoreCase(v)) {
                        return ParseResult.ok(choice);
                    }
                }
                if (choices.isEmpty()) {
                    return ParseResult.ok(v);
                }
                return ParseResult.error("ожидалось одно из: " + joinChoices(choices));
            }
            case PLAYER:
            case WORLD: {
                String v = value.trim();
                if (v.isEmpty()) return ParseResult.error("ожидалось значение (" + type.displayName() + ")");
                return ParseResult.ok(v);
            }
            case RESOURCE_ID: {
                String v = value.trim();
                if (v.isEmpty()) return ParseResult.error("ожидался идентификатор ресурса (namespace:path)");
                return ParseResult.ok(v);
            }
            case POSITION: {
                String v = value.trim();
                if (v.isEmpty()) return ParseResult.error("ожидалась позиция/координата");
                return ParseResult.ok(v);
            }
            case GREEDY_STRING:
            case STRING:
            case WORD:
            default:
                return ParseResult.ok(value);
        }
    }

    /**
     * Возвращает подсказки для аргумента. Для {@code BOOL} при отсутствии кастомного провайдера
     * возвращает {@code true/false}. Для {@code CHOICE} возвращает допустимые варианты.
     */
    public @NotNull List<String> suggest(@NotNull CommandContext context) {
        if (suggestions != null) {
            List<String> result = suggestions.suggest(context);
            return result == null ? Collections.<String>emptyList() : result;
        }
        if (type == Type.BOOL) {
            return Arrays.asList("true", "false");
        }
        if (type == Type.CHOICE) {
            return choices;
        }
        return Collections.emptyList();
    }

    /** @return токен использования для справки */
    public @NotNull String usageToken() {
        String n = name == null ? "arg" : name;
        if (isGreedy()) return required ? "<" + n + "...>" : "[" + n + "...]";
        return required ? "<" + n + ">" : "[" + n + "]";
    }

    private static String joinChoices(List<String> choices) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < choices.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(choices.get(i));
        }
        return sb.toString();
    }
}
