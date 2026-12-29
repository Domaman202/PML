package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Простой локализуемый каталог сообщений команд (код/ключ -> текст). */
public final class CommandMessages {
    private final Map<String, String> messages = new ConcurrentHashMap<String, String>();
    private final String locale;

    public CommandMessages() { this("ru"); }

    public CommandMessages(String locale) {
        this.locale = locale == null ? "ru" : locale;
        // defaults (ru)
        put("command.error.unknown_subcommand", "Неизвестная подкоманда: {value}");
        put("command.error.no_permission", "Нет прав: {node}");
        put("command.error.player_only", "Эту команду может использовать только игрок.");
        put("command.error.console_only", "Эту команду может выполнять только консоль.");
        put("command.error.arg_player_only", "Аргумент '{arg}' доступен только игроку.");
        put("command.error.arg_console_only", "Аргумент '{arg}' доступен только консоли.");
        put("command.error.arg_no_permission", "Нет прав для аргумента '{arg}': {node}");
        put("command.error.too_many", "Слишком много аргументов: неожиданный '{value}'.");
        put("command.error.not_enough", "Недостаточно аргументов: отсутствует аргумент '{arg}'.");
        put("command.error.invalid_arg", "Неверный аргумент '{arg}': '{value}' ({reason}).");
        put("command.error.not_enough_tokens", "Недостаточно аргументов: '{arg}' требует {arity} токен(ов).");
        put("command.error.parse", "{message}");
        put("command.error.execution", "Ошибка выполнения команды: {reason}");
        put("command.usage", "Использование: {usage}");
    }

    public @NotNull String locale() { return locale; }

    public void put(@NotNull String key, @NotNull String value) {
        if (key == null || value == null) return;
        messages.put(key, value);
    }

    public @NotNull String format(@NotNull String key, @NotNull Map<String, String> args, @NotNull String fallback) {
        String t = messages.get(key);
        if (t == null) t = fallback;
        if (t == null) t = key;
        if (args != null) {
            for (Map.Entry<String,String> e : args.entrySet()) {
                t = t.replace("{" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
            }
        }
        return t;
    }

    public @NotNull String format(@NotNull CommandError error) {
        return format(error.code(), error.args(), error.message());
    }
}
