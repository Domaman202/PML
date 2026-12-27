package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Контекст выполнения команды.
 */
public interface CommandContext {

    /** @return отправитель команды (никогда не {@code null}) */
    @NotNull CommandSender sender();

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

    /** Отправляет сообщение отправителю. */
    default void reply(@NotNull String message) {
        sender().sendMessage(message);
    }
}
