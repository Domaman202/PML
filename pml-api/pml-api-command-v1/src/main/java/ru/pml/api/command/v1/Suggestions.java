package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.CommandContext;
import ru.pml.api.command.v1.RichSuggestionProvider;
import ru.pml.api.command.v1.SuggestionContext;
import ru.pml.api.command.v1.SuggestionProvider;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Хелперы для подсказок команд (v2).
 */
public final class Suggestions {
    private Suggestions() {}

    /** Фиксированный список подсказок. */
    public static @NotNull SuggestionProvider fixed(@NotNull String... values) {
        final List<String> list = values == null ? Collections.<String>emptyList() : Arrays.asList(values);
        return ctx -> list;
    }

    /** Фиксированный список подсказок. */
    public static @NotNull SuggestionProvider fixed(@NotNull Collection<String> values) {
        final List<String> list = values == null ? Collections.<String>emptyList() : new ArrayList<String>(values);
        return ctx -> list;
    }

    /** Динамические подсказки по контексту. */
    public static @NotNull SuggestionProvider dynamic(@NotNull Function<CommandContext, Collection<String>> fn) {
        return ctx -> {
            Collection<String> r = fn.apply(ctx);
            if (r == null) return Collections.emptyList();
            return (r instanceof List) ? (List<String>) r : new ArrayList<String>(r);
        };
    }

    /** Контекстные подсказки (есть prefix/argIndex/previousArgs). */
    public static @NotNull SuggestionProvider contextual(@NotNull Function<SuggestionContext, Collection<String>> fn) {
        return (RichSuggestionProvider) ctx -> {
            Collection<String> r = fn.apply(ctx);
            if (r == null) return Collections.emptyList();
            return (r instanceof List) ? (List<String>) r : new ArrayList<String>(r);
        };
    }

    /** Фильтрует подсказки по уже введённому префиксу текущего аргумента. */
    public static @NotNull List<String> filterByPrefix(@NotNull CommandContext ctx, @NotNull Collection<String> values) {
        String prefix = "";
        if (ctx instanceof SuggestionContext) {
            prefix = ((SuggestionContext) ctx).prefix();
        } else {
            List<String> args = ctx.args();
            if (!args.isEmpty()) prefix = args.get(args.size() - 1);
        }
        String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<String>();
        for (String v : values) {
            if (v == null) continue;
            if (p.isEmpty() || v.toLowerCase(Locale.ROOT).startsWith(p)) out.add(v);
        }
        return out;
    }
}
