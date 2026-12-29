package ru.pml.adapter.loader.fabric.mc_26_1_2;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.BuiltInRegistries;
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
        ensureWordAnyArgRegistered();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerAll(dispatcher));
    }

    private static volatile boolean wordAnyRegistered;
    private static volatile boolean wordAnyAvailable;
    private static synchronized void ensureWordAnyArgRegistered() {
        if (wordAnyRegistered) return;
        try {
            Object registry = BuiltInRegistries.COMMAND_ARGUMENT_TYPE;
            // Unfreeze if needed (modern MC freezes built-in registries)
            boolean wasFrozen = false;
            java.lang.reflect.Field frozenField = null;
            try {
                frozenField = registry.getClass().getDeclaredField("frozen");
                frozenField.setAccessible(true);
                wasFrozen = frozenField.getBoolean(registry);
                if (wasFrozen) frozenField.set(registry, Boolean.FALSE);
            } catch (Throwable ignored) {}
            try {
                java.lang.reflect.Field intrusive = registry.getClass().getDeclaredField("unregisteredIntrusiveHolders");
                intrusive.setAccessible(true);
                if (intrusive.get(registry) == null) intrusive.set(registry, new java.util.IdentityHashMap<>());
            } catch (Throwable ignored) {}

            java.lang.reflect.Method m = ArgumentTypeInfos.class.getDeclaredMethod(
                    "register", net.minecraft.core.Registry.class, String.class, Class.class,
                    net.minecraft.commands.synchronization.ArgumentTypeInfo.class);
            m.setAccessible(true);
            m.invoke(null, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, "pml:word_any",
                    WordAnyArgumentType.class, SingletonArgumentInfo.contextFree(WordAnyArgumentType::wordAny));
            wordAnyAvailable = true;

            // Re-freeze best-effort
            try {
                if (frozenField != null && wasFrozen) frozenField.set(registry, Boolean.TRUE);
                try {
                    java.lang.reflect.Field intrusive = registry.getClass().getDeclaredField("unregisteredIntrusiveHolders");
                    intrusive.setAccessible(true);
                    intrusive.set(registry, null);
                } catch (Throwable ignored2) {}
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            // keep wordAnyAvailable=false -> fallback to safe built-in types
            System.err.println("[PML] Could not register word_any arg type: " + t);
        }
        wordAnyRegistered = true;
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

        // Typed args for leaf nodes (shows arg names/types in Brigadier).
        if (spec.children().isEmpty()) {
            attachArgs(node, spec, canonicalRoot);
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

        // Typed args for leaf nodes (shows arg names/types in Brigadier).
        if (spec.children().isEmpty()) {
            attachArgs(node, spec, canonicalRoot);
        }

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

    private void attachArgs(LiteralArgumentBuilder<Object> node, CommandSpec spec, String canonicalRoot) {
        List<ru.pml.api.command.v1.CommandArg> args = spec.args();
        if (args == null || args.isEmpty()) return;
        attachArgsChain(node, spec, canonicalRoot, args, 0);
    }

    private void attachArgsChain(ArgumentBuilder<Object, ?> parent, CommandSpec spec, String canonicalRoot, List<ru.pml.api.command.v1.CommandArg> args, int index) {
        if (index >= args.size()) return;
        ru.pml.api.command.v1.CommandArg a = args.get(index);
        boolean isLast = (index == args.size() - 1);
        boolean forceGreedyTail = !isLast && !wordAnyAvailable && isWordLike(a);
        RequiredArgumentBuilder<Object, ?> argNode = buildArgNode(a, isLast, forceGreedyTail);
        argNode.requires(src -> canUse(src, spec.permission()));
        argNode.suggests((ctx, builder) -> suggest(ctx, canonicalRoot, builder));
        // Allow executing here (PML validates required args); this also supports optional tail args.
        argNode.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));
        // Chain next arg unless we had to collapse into a greedy tail.
        if (!forceGreedyTail) {
            attachArgsChain(argNode, spec, canonicalRoot, args, index + 1);
        }
        parent.then(argNode);
    }

    private boolean isWordLike(ru.pml.api.command.v1.CommandArg arg) {
        switch (arg.type()) {
            case WORD:
            case STRING:
            case PLAYER:
            case WORLD:
            case CHOICE:
            case UUID:
            case LONG:
                return !arg.isGreedy();
            default:
                return false;
        }
    }

    private RequiredArgumentBuilder<Object, ?> buildArgNode(ru.pml.api.command.v1.CommandArg arg, boolean isLast, boolean forceGreedyTail) {
        String name = arg.name();
        switch (arg.type()) {
            case INT:
                return RequiredArgumentBuilder.<Object, Integer>argument(name, IntegerArgumentType.integer());
            case DOUBLE:
                return RequiredArgumentBuilder.<Object, Double>argument(name, DoubleArgumentType.doubleArg());
            case BOOL:
                return RequiredArgumentBuilder.<Object, Boolean>argument(name, BoolArgumentType.bool());
            case GREEDY_STRING:
                return RequiredArgumentBuilder.<Object, String>argument(name, StringArgumentType.greedyString());
            case WORD:
            case STRING:
            case PLAYER:
            case WORLD:
            case CHOICE:
            case UUID:
            case LONG:
            default:
                if (arg.isGreedy() || isLast || forceGreedyTail) {
                    return RequiredArgumentBuilder.<Object, String>argument(name, StringArgumentType.greedyString());
                }
                return RequiredArgumentBuilder.<Object, String>argument(name, WordAnyArgumentType.wordAny());
        }
    }

    /** Like word(), but allows ':' and other non-space chars (needed for resource ids). */
    private static final class WordAnyArgumentType implements com.mojang.brigadier.arguments.ArgumentType<String> {
        private static final WordAnyArgumentType INSTANCE = new WordAnyArgumentType();
        static WordAnyArgumentType wordAny() { return INSTANCE; }
        @Override
        public String parse(StringReader reader) {
            int start = reader.getCursor();
            while (reader.canRead() && reader.peek() != ' ') {
                reader.skip();
            }
            return reader.getString().substring(start, reader.getCursor());
        }
        @Override
        public java.util.Collection<String> getExamples() {
            return java.util.Arrays.asList("minecraft:diamond", "stone", "player");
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
