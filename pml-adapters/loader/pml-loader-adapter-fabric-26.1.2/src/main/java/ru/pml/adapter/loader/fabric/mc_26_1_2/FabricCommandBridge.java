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
import ru.pml.api.lifecycle.v1.CommandEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.loader.api.PlatformContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Bridges PML CommandService to Fabric Brigadier.
 *
 * <p>Registers literal subcommand nodes for better native autocomplete/help,
 * while keeping greedy-args fallback so PML dispatcher remains authoritative.</p>
 */
final class FabricCommandBridge {

    private final CommandService commands;
    private final PermissionService permissions;
    private final PlatformContext context;

    FabricCommandBridge(CommandService commands, PermissionService permissions) {
        this(commands, permissions, null);
    }

    FabricCommandBridge(CommandService commands, PermissionService permissions, PlatformContext context) {
        this.commands = commands;
        this.permissions = permissions;
        this.context = context;
    }

    void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerAll(dispatcher));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void registerAll(CommandDispatcher<?> dispatcherRaw) {
        CommandDispatcher<Object> dispatcher = (CommandDispatcher<Object>) dispatcherRaw;
        for (CommandSpec spec : commands.commands()) {
            dispatcher.register(buildLiteral(spec.name(), spec.name(), spec));
            for (String alias : spec.aliases()) {
                if (alias != null && !alias.trim().isEmpty()) {
                    dispatcher.register(buildLiteral(alias, spec.name(), spec));
                }
            }
        }
    }

    private LiteralArgumentBuilder<Object> buildLiteral(String literal, String canonicalRoot, CommandSpec spec) {
        LiteralArgumentBuilder<Object> node = LiteralArgumentBuilder.<Object>literal(literal);
        node.requires(src -> canUse(src, spec.permission()));

        // Execute this node directly (e.g. "/pml", "/pml list")
        node.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));

        // Greedy args fallback for positional args / unknown-tail handling by PML dispatcher.
        // Attach only where useful (handler present, or node has args). Root groups still need it for "help" etc.
        if (spec.handler() != null || !spec.args().isEmpty() || spec.children().isEmpty()) {
            node.then(RequiredArgumentBuilder.<Object, String>argument("args", StringArgumentType.greedyString())
                    .requires(src -> canUse(src, spec.permission()))
                    .suggests((ctx, builder) -> suggest(ctx, canonicalRoot, builder))
                    .executes(ctx -> {
                        String raw = StringArgumentType.getString(ctx, "args");
                        List<String> args = splitArgs(raw);
                        // When attached to a child literal, the literal path is already in context; rebuild full path args.
                        return execute(ctx, canonicalRoot, withPathPrefix(ctx, canonicalRoot, args));
                    }));
        } else {
            // For group nodes, still provide suggestions after space (children handled by literals, but help/args may vary)
            node.then(RequiredArgumentBuilder.<Object, String>argument("args", StringArgumentType.greedyString())
                    .requires(src -> canUse(src, spec.permission()))
                    .suggests((ctx, builder) -> suggest(ctx, canonicalRoot, builder))
                    .executes(ctx -> {
                        String raw = StringArgumentType.getString(ctx, "args");
                        List<String> args = splitArgs(raw);
                        return execute(ctx, canonicalRoot, withPathPrefix(ctx, canonicalRoot, args));
                    }));
        }

        // Native literal children for discoverability/autocomplete.
        for (CommandSpec child : spec.children()) {
            node.then(buildChildLiteral(child, canonicalRoot));
            for (String alias : child.aliases()) {
                if (alias != null && !alias.trim().isEmpty()) {
                    node.then(buildChildLiteral(aliasChild(alias, child), canonicalRoot));
                }
            }
        }

        return node;
    }

    private static CommandSpec aliasChild(String alias, CommandSpec child) {
        // Reuse child metadata/handler but expose under alias literal.
        CommandSpec.Builder b = CommandSpec.builder(alias)
                .description(child.description())
                .permission(child.permission())
                .hidden(child.hidden());
        for (CommandSpec gc : child.children()) b.then(gc);
        // args
        try {
            for (ru.pml.api.command.v1.CommandArg arg : child.args()) b.arg(arg);
        } catch (Throwable ignored) {}
        if (child.handler() != null) b.executes(child.handler());
        return b.build();
    }

    private LiteralArgumentBuilder<Object> buildChildLiteral(CommandSpec spec, String canonicalRoot) {
        LiteralArgumentBuilder<Object> node = LiteralArgumentBuilder.<Object>literal(spec.name());
        node.requires(src -> canUse(src, spec.permission()));
        node.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));

        // Greedy tail for this node.
        node.then(RequiredArgumentBuilder.<Object, String>argument("args", StringArgumentType.greedyString())
                .requires(src -> canUse(src, spec.permission()))
                .suggests((ctx, builder) -> suggest(ctx, canonicalRoot, builder))
                .executes(ctx -> {
                    String raw = StringArgumentType.getString(ctx, "args");
                    List<String> tail = splitArgs(raw);
                    return execute(ctx, canonicalRoot, withPathPrefix(ctx, canonicalRoot, tail));
                }));

        for (CommandSpec child : spec.children()) {
            node.then(buildChildLiteral(child, canonicalRoot));
            for (String alias : child.aliases()) {
                if (alias != null && !alias.trim().isEmpty()) {
                    node.then(buildChildLiteral(aliasChild(alias, child), canonicalRoot));
                }
            }
        }
        return node;
    }

    private List<String> extractArgs(CommandContext<Object> ctx, String canonicalRoot) {
        // Parse from input: "/<root> <args...>"
        try {
            String input = ctx.getInput();
            if (input == null) return Collections.emptyList();
            String s = input.trim();
            if (s.startsWith("/")) s = s.substring(1);
            List<String> parts = splitArgs(s);
            if (parts.isEmpty()) return Collections.emptyList();
            // drop root literal token
            if (parts.size() == 1) return Collections.emptyList();
            return new ArrayList<String>(parts.subList(1, parts.size()));
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    private List<String> withPathPrefix(CommandContext<Object> ctx, String canonicalRoot, List<String> tail) {
        // Brigadier gives us only the greedy tail for this node; recover literal path from input.
        List<String> full = extractArgs(ctx, canonicalRoot);
        if (full.isEmpty()) return tail;
        // extractArgs parses full input, so it's the best source.
        return full;
    }

    private List<String> extractArgsForCompletion(String input) {
        if (input == null) return Collections.singletonList("");
        String s = input;
        if (s.startsWith("/")) s = s.substring(1);
        int sp = s.indexOf(' ');
        if (sp < 0) return Collections.singletonList("");
        String afterRoot = s.substring(sp + 1);
        return splitArgsForCompletion(afterRoot);
    }

    private boolean canUse(Object source, String permission) {
        try {
            CommandSender sender = new FabricCommandSender(source, permissions);
            return permission == null || permission.trim().isEmpty() || sender.hasPermission(permission);
        } catch (Throwable t) {
            return false;
        }
    }

    private int execute(CommandContext<Object> ctx, String commandName, List<String> args) {
        try {
            CommandSender sender = new FabricCommandSender(ctx.getSource(), permissions);
            String line = commandName + (args == null || args.isEmpty() ? "" : " " + String.join(" ", args));
            if (context != null) {
                EventBus bus = context.optionalService(EventBus.class).orElse(null);
                if (bus != null) {
                    CommandEvents.Dispatch ev = new CommandEvents.Dispatch(context, ctx.getSource(), sender.name(), line);
                    bus.post(ev);
                    if (ev.isCancelled()) return 0;
                    // If command line changed, best-effort: re-dispatch through PML service.
                    if (ev.commandLine() != null && !ev.commandLine().equals(line)) {
                        List<String> parts = splitArgs(ev.commandLine());
                        if (!parts.isEmpty()) {
                            String newName = parts.get(0);
                            List<String> newArgs = parts.size() > 1 ? parts.subList(1, parts.size()) : Collections.<String>emptyList();
                            commands.dispatch(sender, newName, new ArrayList<String>(newArgs));
                            return 1;
                        }
                    }
                }
            }
            commands.dispatch(sender, commandName, args);
            return 1;
        } catch (Throwable t) {
            ru.pml.loader.api.Logger.get("PML").error("Command bridge execution failed", t);
            return 0;
        }
    }

    private CompletableFuture<Suggestions> suggest(CommandContext<Object> ctx, String commandName, SuggestionsBuilder builder) {
        try {
            CommandSender sender = new FabricCommandSender(ctx.getSource(), permissions);
            String input = ctx.getInput();
            List<String> args = extractArgsForCompletion(input);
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
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isWhitespace(c)) {
                if (cur.length() > 0) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
            } else {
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
