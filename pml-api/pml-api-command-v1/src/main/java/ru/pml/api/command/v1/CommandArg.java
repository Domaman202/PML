package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Positional argument metadata for command help/suggestions.
 */
public final class CommandArg {
    private final String name;
    private final String description;
    private final boolean required;
    private final boolean greedy;
    private final SuggestionProvider suggestions;

    private CommandArg(String name, String description, boolean required, boolean greedy, SuggestionProvider suggestions) {
        this.name = name;
        this.description = description;
        this.required = required;
        this.greedy = greedy;
        this.suggestions = suggestions;
    }

    public static @NotNull CommandArg of(@NotNull String name) {
        return new CommandArg(name, "", true, false, null);
    }

    public static @NotNull CommandArg optional(@NotNull String name) {
        return new CommandArg(name, "", false, false, null);
    }

    public static @NotNull CommandArg greedy(@NotNull String name) {
        return new CommandArg(name, "", true, true, null);
    }

    public @NotNull CommandArg description(@NotNull String description) {
        return new CommandArg(name, description == null ? "" : description, required, greedy, suggestions);
    }

    public @NotNull CommandArg optional() {
        return new CommandArg(name, description, false, greedy, suggestions);
    }

    public @NotNull CommandArg required() {
        return new CommandArg(name, description, true, greedy, suggestions);
    }

    public @NotNull CommandArg greedy(boolean greedy) {
        return new CommandArg(name, description, required, greedy, suggestions);
    }

    public @NotNull CommandArg suggests(@Nullable SuggestionProvider suggestions) {
        return new CommandArg(name, description, required, greedy, suggestions);
    }

    public @NotNull String name() { return name; }
    public @NotNull String description() { return description; }
    public boolean isRequired() { return required; }
    public boolean isGreedy() { return greedy; }
    public @Nullable SuggestionProvider suggestions() { return suggestions; }

    public @NotNull List<String> suggest(@NotNull CommandContext context) {
        if (suggestions == null) return Collections.emptyList();
        List<String> result = suggestions.suggest(context);
        return result == null ? Collections.<String>emptyList() : result;
    }

    public @NotNull String usageToken() {
        String n = name == null ? "arg" : name;
        if (greedy) return required ? "<" + n + "...>" : "[" + n + "...]";
        return required ? "<" + n + ">" : "[" + n + "]";
    }
}
