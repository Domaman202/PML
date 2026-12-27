package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Provides tab-completion suggestions for an argument.
 */
@FunctionalInterface
public interface SuggestionProvider {
    /**
     * @param context command context (args include current tokens)
     * @return suggestions (never {@code null})
     */
    @NotNull List<String> suggest(@NotNull CommandContext context);
}
