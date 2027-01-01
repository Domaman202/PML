package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.text.v1.Text;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Контекст выполнения команды.
 */
public interface CommandContext {

    /** @return отправитель команды (никогда не {@code null}) */
    @NotNull CommandSender sender();

    /** @return UUID отправителя или {@code null}, если отсутствует */
    default @Nullable UUID senderId() {
        return sender().uniqueId();
    }

    /** Отправляет текстовый компонент отправителю команды. */
    default void reply(@NotNull Text message) {
        sender().sendMessage(message);
    }

    /** @return {@code true}, если команду выполняет игрок */
    default boolean isPlayer() {
        return sender().isPlayer();
    }

    /** @return {@code true}, если команду выполняет консоль/сервер */
    default boolean isConsole() {
        return sender().isConsole();
    }

    /** @return имя отправителя команды */
    default @NotNull String senderName() {
        return sender().name();
    }

    /**
     * Требует, чтобы команду выполнял игрок.
     *
     * @throws IllegalStateException если отправитель не игрок
     */
    default void requirePlayer() {
        if (!isPlayer()) {
            throw new IllegalStateException("Эта команда доступна только для игрока.");
        }
    }

    /**
     * Требует, чтобы команду выполняла консоль.
     *
     * @throws IllegalStateException если отправитель не консоль
     */
    default void requireConsole() {
        if (!isConsole()) {
            throw new IllegalStateException("Эта команда доступна только для консоли.");
        }
    }

    /** @return использованная корневая метка команды (никогда не {@code null}) */
    @NotNull String label();

    /** @return путь команды (корень + выбранные подкоманды), никогда не {@code null} */
    @NotNull List<String> path();

    /** @return необработанные токены аргументов после совпавшего пути команды (никогда не {@code null}) */
    @NotNull List<String> args();

    /** @return необработанная строка аргументов после совпавшего пути команды (никогда не {@code null}) */
    @NotNull String rawArgs();

    /** @return аргумент по индексу или {@code null} */
    default @Nullable String arg(int index) {
        List<String> args = args();
        if (index < 0 || index >= args.size()) return null;
        return args.get(index);
    }

    /** @return аргумент по индексу или значение по умолчанию */
    default @NotNull String arg(int index, @NotNull String fallback) {
        String v = arg(index);
        return v != null ? v : fallback;
    }

    /**
     * Возвращает распарсенные именованные аргументы (имя -&gt; значение).
     * Реализация по умолчанию возвращает пустую карту для обратной совместимости.
     */
    default @NotNull Map<String, Object> parsed() {
        return Collections.emptyMap();
    }

    /** @return распарсенное значение по имени или {@code null} */
    default @Nullable Object get(@NotNull String name) {
        if (name == null) return null;
        return parsed().get(name);
    }

    /**
     * Типизированное получение аргумента по token-объекту (API v2 стиль).
     */
    default <T> @Nullable T get(@NotNull CommandArg<T> arg) {
        if (arg == null) return null;
        return arg.get(this);
    }

    /**
     * Типизированное получение аргумента по token-объекту с fallback.
     */
    default <T> @NotNull T get(@NotNull CommandArg<T> arg, @NotNull T fallback) {
        if (arg == null) return fallback;
        return arg.getOrDefault(this, fallback);
    }

    /** @return распарсенное значение по индексу или {@code null} (если контекст не хранит позиционные значения) */
    default @Nullable Object get(int index) {
        return arg(index);
    }

    /** @return строковое значение аргумента по индексу или {@code null} */
    default @Nullable String getString(int index) {
        Object v = get(index);
        if (v != null) return String.valueOf(v);
        return arg(index);
    }

    /** @return строковое значение аргумента по индексу или значение по умолчанию */
    default @NotNull String getString(int index, @NotNull String fallback) {
        String v = getString(index);
        return v != null ? v : fallback;
    }

    /** @return строковое значение именованного аргумента или {@code null} */
    default @Nullable String getString(@NotNull String name) {
        Object v = get(name);
        return v == null ? null : String.valueOf(v);
    }

    /** @return строковое значение именованного аргумента или значение по умолчанию */
    default @NotNull String getString(@NotNull String name, @NotNull String fallback) {
        String v = getString(name);
        return v != null ? v : fallback;
    }

    /** @return целое значение аргумента по индексу */
    default int getInt(int index) {
        Object v = get(index);
        if (v instanceof Number) return ((Number) v).intValue();
        String raw = arg(index);
        if (raw == null) throw new IllegalArgumentException("Аргумент с индексом " + index + " отсутствует");
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Аргумент с индексом " + index + " должен быть целым числом (int): '" + raw + "'");
        }
    }

    /** @return целое значение аргумента по индексу или значение по умолчанию */
    default int getInt(int index, int fallback) {
        Object v = get(index);
        if (v instanceof Number) return ((Number) v).intValue();
        String raw = arg(index);
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** @return целое значение именованного аргумента */
    default int getInt(@NotNull String name) {
        Object v = get(name);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v == null) throw new IllegalArgumentException("Аргумент '" + name + "' отсутствует");
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Аргумент '" + name + "' должен быть целым числом (int): '" + v + "'");
        }
    }

    /** @return целое значение именованного аргумента или значение по умолчанию */
    default int getInt(@NotNull String name, int fallback) {
        Object v = get(name);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v == null) return fallback;
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** @return long-значение аргумента по индексу */
    default long getLong(int index) {
        Object v = get(index);
        if (v instanceof Number) return ((Number) v).longValue();
        String raw = arg(index);
        if (raw == null) throw new IllegalArgumentException("Аргумент с индексом " + index + " отсутствует");
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Аргумент с индексом " + index + " должен быть целым числом (long): '" + raw + "'");
        }
    }

    /** @return long-значение аргумента по индексу или значение по умолчанию */
    default long getLong(int index, long fallback) {
        Object v = get(index);
        if (v instanceof Number) return ((Number) v).longValue();
        String raw = arg(index);
        if (raw == null) return fallback;
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** @return long-значение именованного аргумента */
    default long getLong(@NotNull String name) {
        Object v = get(name);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v == null) throw new IllegalArgumentException("Аргумент '" + name + "' отсутствует");
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Аргумент '" + name + "' должен быть целым числом (long): '" + v + "'");
        }
    }

    /** @return long-значение именованного аргумента или значение по умолчанию */
    default long getLong(@NotNull String name, long fallback) {
        Object v = get(name);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v == null) return fallback;
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** @return логическое значение аргумента по индексу */
    default boolean getBool(int index) {
        Object v = get(index);
        if (v instanceof Boolean) return (Boolean) v;
        String raw = arg(index);
        if (raw == null) throw new IllegalArgumentException("Аргумент с индексом " + index + " отсутствует");
        Boolean parsed = parseBool(raw);
        if (parsed == null) throw new IllegalArgumentException("Аргумент с индексом " + index + " должен быть true/false: '" + raw + "'");
        return parsed;
    }

    /** @return логическое значение аргумента по индексу или значение по умолчанию */
    default boolean getBool(int index, boolean fallback) {
        Object v = get(index);
        if (v instanceof Boolean) return (Boolean) v;
        String raw = arg(index);
        if (raw == null) return fallback;
        Boolean parsed = parseBool(raw);
        return parsed == null ? fallback : parsed;
    }

    /** @return логическое значение именованного аргумента */
    default boolean getBool(@NotNull String name) {
        Object v = get(name);
        if (v instanceof Boolean) return (Boolean) v;
        if (v == null) throw new IllegalArgumentException("Аргумент '" + name + "' отсутствует");
        Boolean parsed = parseBool(String.valueOf(v));
        if (parsed == null) throw new IllegalArgumentException("Аргумент '" + name + "' должен быть true/false: '" + v + "'");
        return parsed;
    }

    /** @return логическое значение именованного аргумента или значение по умолчанию */
    default boolean getBool(@NotNull String name, boolean fallback) {
        Object v = get(name);
        if (v instanceof Boolean) return (Boolean) v;
        if (v == null) return fallback;
        Boolean parsed = parseBool(String.valueOf(v));
        return parsed == null ? fallback : parsed;
    }

    /** @return дробное значение именованного аргумента */
    default double getDouble(@NotNull String name) {
        Object v = get(name);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v == null) throw new IllegalArgumentException("Аргумент '" + name + "' отсутствует");
        try { return Double.parseDouble(String.valueOf(v).trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Аргумент '" + name + "' должен быть числом (double): '" + v + "'"); }
    }

    /** @return дробное значение именованного аргумента или значение по умолчанию */
    default double getDouble(@NotNull String name, double fallback) {
        Object v = get(name);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v == null) return fallback;
        try { return Double.parseDouble(String.valueOf(v).trim()); }
        catch (NumberFormatException e) { return fallback; }
    }

    /** @return UUID именованного аргумента или {@code null} */
    default @Nullable UUID getUuid(@NotNull String name) {
        Object v = get(name);
        if (v instanceof UUID) return (UUID) v;
        if (v == null) return null;
        try { return UUID.fromString(String.valueOf(v).trim()); } catch (IllegalArgumentException e) { return null; }
    }

    /** @return UUID именованного аргумента или ошибка */
    default @NotNull UUID requireUuid(@NotNull String name) {
        UUID v = getUuid(name);
        if (v == null) throw new IllegalArgumentException("Аргумент '" + name + "' должен быть UUID");
        return v;
    }


    /** Отправляет сообщение отправителю. */
    default void reply(@NotNull String message) {
        sender().sendMessage(message);
    }

    /**
     * Парсит булево значение из строки.
     * @return {@code Boolean} или {@code null}, если значение не распознано
     */
    static @Nullable Boolean parseBool(@Nullable String raw) {
        if (raw == null) return null;
        String v = raw.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(v) || "1".equals(v) || "yes".equals(v) || "on".equals(v)) return Boolean.TRUE;
        if ("false".equals(v) || "0".equals(v) || "no".equals(v) || "off".equals(v)) return Boolean.FALSE;
        return null;
    }
}
