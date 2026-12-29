package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Контекст автодополнения аргумента.
 */
public interface SuggestionContext extends CommandContext {
    /** Индекс аргумента в спецификации, который сейчас дополняется. */
    int argIndex();

    /** Текущий префикс (то, что пользователь уже ввёл в дополняемом токене). */
    @NotNull String prefix();

    /** Уже введённые токены аргументов (без текущего префикса). */
    @NotNull List<String> previousArgs();

    /** Спецификация аргумента, который дополняется. */
    @NotNull CommandArg<?> arg();
}
