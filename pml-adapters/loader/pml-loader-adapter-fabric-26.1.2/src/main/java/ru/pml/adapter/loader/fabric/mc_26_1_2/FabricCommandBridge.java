package ru.pml.adapter.loader.fabric.mc_26_1_2;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Bridges PML CommandService to Fabric Brigadier.
 */
final class FabricCommandBridge {

    private final CommandService commands;

    FabricCommandBridge(CommandService commands) {
        this.commands = commands;
    }

    void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerAll(dispatcher));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void registerAll(CommandDispatcher<?> dispatcherRaw) {
        CommandDispatcher<Object> dispatcher = (CommandDispatcher<Object>) dispatcherRaw;
        for (CommandSpec spec : commands.commands()) {
            registerRoot(dispatcher, spec.name(), spec.name());
            for (String alias : spec.aliases()) {
                if (alias != null && !alias.trim().isEmpty()) {
                    registerRoot(dispatcher, alias, spec.name());
                }
            }
        }
    }

    private void registerRoot(CommandDispatcher<Object> dispatcher, String literal, String canonicalName) {
        LiteralArgumentBuilder<Object> root = LiteralArgumentBuilder.literal(literal);
        root.executes(ctx -> execute(ctx, canonicalName, Collections.<String>emptyList()));
        root.then(RequiredArgumentBuilder.<Object, String>argument("args", StringArgumentType.greedyString())
                .suggests((ctx, builder) -> suggest(ctx, canonicalName, builder))
                .executes(ctx -> {
                    String raw = StringArgumentType.getString(ctx, "args");
                    return execute(ctx, canonicalName, splitArgs(raw));
                }));
        dispatcher.register(root);
    }

    private int execute(CommandContext<Object> ctx, String commandName, List<String> args) {
        try {
            CommandSender sender = new FabricCommandSender(ctx.getSource());
            commands.dispatch(sender, commandName, args);
            return 1;
        } catch (Throwable t) {
            t.printStackTrace(System.err);
            return 0;
        }
    }

    private CompletableFuture<Suggestions> suggest(CommandContext<Object> ctx, String commandName, SuggestionsBuilder builder) {
        try {
            CommandSender sender = new FabricCommandSender(ctx.getSource());
            String remaining = builder.getRemaining();
            List<String> args = splitArgsForCompletion(remaining);
            List<String> suggestions = commands.suggest(sender, commandName, args);
            for (String s : suggestions) {
                if (s != null) builder.suggest(s);
            }
        } catch (Throwable ignored) {
            // no-op
        }
        return builder.buildFuture();
    }

    static List<String> splitArgs(String raw) {
        if (raw == null) return Collections.emptyList();
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return Collections.emptyList();
        return Arrays.asList(trimmed.split("\\s+"));
    }

    static List<String> splitArgsForCompletion(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.singletonList("");
        }
        // Preserve trailing empty token so dispatcher knows we are completing a new arg.
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isWhitespace(c)) {
                if (cur.length() > 0) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
                // skip consecutive spaces but remember there was a separator
            } else {
                // if we had a separator and cur is empty, nothing special
                // but we need to detect "token1 token2 " (trailing space)
                // handle by looking ahead
                cur.append(c);
            }
        }
        boolean endsWithSpace = Character.isWhitespace(raw.charAt(raw.length() - 1));
        if (cur.length() > 0) out.add(cur.toString());
        if (endsWithSpace) out.add("");
        if (out.isEmpty()) out.add("");
        return out;
    }
}
