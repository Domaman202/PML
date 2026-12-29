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
        /** Позиция (один токен). */
        POSITION("позиция"),
        /** Позиция блока (x y z, поддерживает ~ относительные координаты). */
        BLOCK_POS("позиция блока"),
        /** Позиция (x y z, поддерживает ~ относительные координаты). */
        VEC3("позиция xyz"),
        /** Длительность (например 30s, 5m, 2h, 1d, 20t). */
        DURATION("длительность"),
        /** Целое в диапазоне. */
        INT_RANGE("диапазон"),
        /** Дробное в диапазоне. */
        DOUBLE_RANGE("диапазон"),
        /** Игрок: онлайн/оффлайн имя или UUID. */
        OFFLINE_PLAYER("игрок/uuid"),
        /** Enum-значение. */
        ENUM("enum"),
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
        private final CommandError error;

        private ParseResult(Object value, CommandError error) {
            this.value = value;
            this.error = error;
        }

        public static @NotNull ParseResult ok(@Nullable Object value) {
            return new ParseResult(value, null);
        }

        public static @NotNull ParseResult error(@NotNull String error) {
            return new ParseResult(null, CommandError.of("command.arg.invalid", error));
        }

        public static @NotNull ParseResult error(@NotNull String code, @NotNull String error) {
            return new ParseResult(null, CommandError.of(code, error));
        }

        public boolean isSuccess() {
            return error == null;
        }

        public @Nullable Object value() {
            return value;
        }

        public @Nullable String error() {
            return error == null ? null : error.message();
        }

        public @Nullable CommandError errorObject() { return error; }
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
    private final int arity; // how many input tokens this arg consumes
    private final Double min;
    private final Double max;
    private final List<String> enumValues;

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions, List<String> choices) {
        this(name, description, required, greedy, type, suggestions, choices, null, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false, -1, null, null, null);
    }

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions, List<String> choices, Function<T, String> validator) {
        this(name, description, required, greedy, type, suggestions, choices, validator, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false, -1, null, null, null);
    }

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions, List<String> choices,
                       Function<T, String> validator, String permission, ru.pml.api.permission.v1.PermissionDefault permissionDefault, boolean playerOnly, boolean consoleOnly) {
        this(name, description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly, -1, null, null, null);
    }

    private CommandArg(String name, String description, boolean required, boolean greedy, Type type, SuggestionProvider suggestions, List<String> choices,
                       Function<T, String> validator, String permission, ru.pml.api.permission.v1.PermissionDefault permissionDefault, boolean playerOnly, boolean consoleOnly,
                       int arity, Double min, Double max, List<String> enumValues) {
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
        this.arity = arity;
        this.min = min;
        this.max = max;
        if (enumValues == null || enumValues.isEmpty()) this.enumValues = Collections.emptyList();
        else this.enumValues = Collections.unmodifiableList(new ArrayList<String>(enumValues));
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

    /** Позиция блока x y z (3 токена), поддерживает ~ относительные координаты. */
    public static @NotNull CommandArg<Position3> blockPos(@NotNull String name) {
        return new CommandArg<Position3>(name, "", true, false, Type.BLOCK_POS, null, null, null, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false, 3, null, null, null);
    }

    /** Позиция x y z (3 токена), поддерживает ~ относительные координаты. */
    public static @NotNull CommandArg<Position3> vec3(@NotNull String name) {
        return new CommandArg<Position3>(name, "", true, false, Type.VEC3, null, null, null, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false, 3, null, null, null);
    }

    /** Длительность: 20t/5s/2m/1h/1d. Возвращает DurationValue. */
    public static @NotNull CommandArg<DurationValue> duration(@NotNull String name) {
        return new CommandArg<DurationValue>(name, "", true, false, Type.DURATION, null, null);
    }

    /** Целое в диапазоне [min,max]. */
    public static @NotNull CommandArg<Integer> intRange(@NotNull String name, int min, int max) {
        return new CommandArg<Integer>(name, "", true, false, Type.INT_RANGE, null, null, null, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false, 1, Double.valueOf(min), Double.valueOf(max), null);
    }

    /** Дробное в диапазоне [min,max]. */
    public static @NotNull CommandArg<Double> doubleRange(@NotNull String name, double min, double max) {
        return new CommandArg<Double>(name, "", true, false, Type.DOUBLE_RANGE, null, null, null, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false, 1, Double.valueOf(min), Double.valueOf(max), null);
    }

    /** Оффлайн-игрок: имя или UUID. */
    public static @NotNull CommandArg<OfflinePlayerRef> offlinePlayer(@NotNull String name) {
        return new CommandArg<OfflinePlayerRef>(name, "", true, false, Type.OFFLINE_PLAYER, null, null);
    }

    /** Enum аргумент. */
    public static @NotNull CommandArg<String> enumArg(@NotNull String name, @NotNull Class<? extends Enum<?>> enumClass) {
        List<String> vals = new ArrayList<String>();
        for (Object c : enumClass.getEnumConstants()) {
            if (c instanceof Enum<?>) vals.add(((Enum<?>) c).name().toLowerCase(Locale.ROOT));
        }
        return new CommandArg<String>(name, "", true, false, Type.ENUM, null, null, null, null, ru.pml.api.permission.v1.PermissionDefault.OP, false, false, 1, null, null, vals);
    }

    /** Устанавливает описание аргумента. */
    public @NotNull CommandArg<T> description(@NotNull String description) {
        return new CommandArg<T>(name, description == null ? "" : description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly, arity, min, max, enumValues);
    }

    /** Делает аргумент необязательным. */
    public @NotNull CommandArg<T> optional() {
        return new CommandArg<T>(name, description, false, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly, arity, min, max, enumValues);
    }

    /** Делает аргумент обязательным. */
    public @NotNull CommandArg<T> required() {
        return new CommandArg<T>(name, description, true, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly, arity, min, max, enumValues);
    }

    /**
     * Переключает режим greedy. Для обратной совместимости: при {@code true}
     * тип становится {@link Type#GREEDY_STRING}, при {@code false} greedy-тип сохраняется только если он был задан явно.
     */
    public @NotNull CommandArg<T> greedy(boolean greedy) {
        Type nextType = this.type;
        if (greedy) nextType = Type.GREEDY_STRING;
        else if (nextType == Type.GREEDY_STRING) nextType = Type.STRING;
        return new CommandArg<T>(name, description, required, greedy, nextType, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly, arity, min, max, enumValues);
    }

    /** Устанавливает провайдер подсказок. */
    public @NotNull CommandArg<T> suggests(@Nullable SuggestionProvider suggestions) {
        return new CommandArg<T>(name, description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly, arity, min, max, enumValues);
    }

    /** Кастомный валидатор: вернуть null если ок, иначе текст ошибки. */
    public @NotNull CommandArg<T> validate(@Nullable Function<T, String> validator) {
        return new CommandArg<T>(name, description, required, greedy, type, suggestions, choices, validator, permission, permissionDefault, playerOnly, consoleOnly, arity, min, max, enumValues);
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
    /** Кол-во токенов, потребляемых аргументом (<=0 = авто по типу). */
    public int arity() {
        if (arity > 0) return arity;
        if (type == Type.BLOCK_POS || type == Type.VEC3) return 3;
        return 1;
    }
    public @Nullable Double min() { return min; }
    public @Nullable Double max() { return max; }
    public @NotNull List<String> enumValues() { return enumValues; }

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
            case BLOCK_POS:
            case VEC3: {
                String v = value.trim();
                String[] parts = v.split("\\s+");
                if (parts.length != 3) return ParseResult.error("ожидалась позиция: x y z (можно ~)");
                try {
                    boolean rx = parts[0].startsWith("~");
                    boolean ry = parts[1].startsWith("~");
                    boolean rz = parts[2].startsWith("~");
                    double x = parseCoord(parts[0]);
                    double y = parseCoord(parts[1]);
                    double z = parseCoord(parts[2]);
                    return ParseResult.ok(new Position3(x, y, z, rx, ry, rz));
                } catch (Exception e) {
                    return ParseResult.error("неверная позиция: x y z (числа или ~)");
                }
            }
            case DURATION: {
                String v = value.trim().toLowerCase(Locale.ROOT);
                if (v.isEmpty()) return ParseResult.error("ожидалась длительность (например 30s, 5m, 20t)");
                try {
                    long mult = 1L; // ticks
                    String num = v;
                    if (v.endsWith("ms")) { mult = 0L; num = v.substring(0, v.length()-2); long ms = Long.parseLong(num.trim()); return ParseResult.ok(new DurationValue(Math.max(0L, ms/50L), value.trim())); }
                    else if (v.endsWith("t")) { mult = 1L; num = v.substring(0, v.length()-1); }
                    else if (v.endsWith("s")) { mult = 20L; num = v.substring(0, v.length()-1); }
                    else if (v.endsWith("m")) { mult = 20L*60L; num = v.substring(0, v.length()-1); }
                    else if (v.endsWith("h")) { mult = 20L*60L*60L; num = v.substring(0, v.length()-1); }
                    else if (v.endsWith("d")) { mult = 20L*60L*60L*24L; num = v.substring(0, v.length()-1); }
                    long n = Long.parseLong(num.trim());
                    return ParseResult.ok(new DurationValue(Math.max(0L, n * mult), value.trim()));
                } catch (Exception e) {
                    return ParseResult.error("неверная длительность (пример: 20t, 30s, 5m, 1h, 2d)");
                }
            }
            case INT_RANGE: {
                try {
                    int n = Integer.parseInt(value.trim());
                    if (min != null && n < min.intValue()) return ParseResult.error("число должно быть >= " + min.intValue());
                    if (max != null && n > max.intValue()) return ParseResult.error("число должно быть <= " + max.intValue());
                    return ParseResult.ok(Integer.valueOf(n));
                } catch (NumberFormatException e) {
                    return ParseResult.error("ожидалось целое число в диапазоне");
                }
            }
            case DOUBLE_RANGE: {
                try {
                    double n = Double.parseDouble(value.trim());
                    if (min != null && n < min.doubleValue()) return ParseResult.error("число должно быть >= " + min);
                    if (max != null && n > max.doubleValue()) return ParseResult.error("число должно быть <= " + max);
                    return ParseResult.ok(Double.valueOf(n));
                } catch (NumberFormatException e) {
                    return ParseResult.error("ожидалось число в диапазоне");
                }
            }
            case OFFLINE_PLAYER: {
                String v = value.trim();
                if (v.isEmpty()) return ParseResult.error("ожидался ник или UUID игрока");
                try {
                    java.util.UUID uuid = java.util.UUID.fromString(v);
                    return ParseResult.ok(new OfflinePlayerRef(null, uuid));
                } catch (IllegalArgumentException ignored) {
                    return ParseResult.ok(new OfflinePlayerRef(v, null));
                }
            }
            case ENUM: {
                String v = value.trim().toLowerCase(Locale.ROOT);
                for (String ev : enumValues) {
                    if (ev != null && ev.equalsIgnoreCase(v)) return ParseResult.ok(ev);
                }
                if (enumValues.isEmpty()) return ParseResult.ok(v);
                return ParseResult.error("ожидалось одно из: " + joinChoices(enumValues));
            }
            case GREEDY_STRING:
            case STRING:
            case WORD:
            default:
                return ParseResult.ok(value);
        }
    }

    private static double parseCoord(String token) {
        String t = token == null ? "" : token.trim();
        if (t.equals("~")) return 0.0;
        if (t.startsWith("~")) t = t.substring(1);
        if (t.isEmpty()) return 0.0;
        return Double.parseDouble(t);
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
