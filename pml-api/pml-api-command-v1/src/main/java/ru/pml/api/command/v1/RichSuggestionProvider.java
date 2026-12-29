package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

/**
 * Провайдер подсказок с доступом к позиции/префиксу.
 */
@FunctionalInterface
public interface RichSuggestionProvider extends SuggestionProvider {
    @NotNull List<String> suggest(@NotNull SuggestionContext context);

    @Override
    default @NotNull List<String> suggest(@NotNull CommandContext context) {
        if (context instanceof SuggestionContext) {
            return suggest((SuggestionContext) context);
        }
        return Collections.emptyList();
    }
}
