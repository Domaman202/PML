package ru.pml.adapter.loader.fabric.mc_26_1_2;

import com.mojang.brigadier.CommandDispatcher;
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
import net.minecraft.commands.arguments.IdentifierArgument;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.lifecycle.v1.CommandEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.loader.api.PlatformContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.permission.v1.PermissionContext;
import ru.pml.loader.api.Logger;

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
        final String effectivePerm = spec.permission();
        final PermissionDefault effectiveDef = spec.permissionDefault();
        node.requires(src -> canUse(src, effectivePerm, effectiveDef));

        // Execute this node directly (e.g. "/pml", "/pml list")
        node.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));

        // Typed args (also for nodes that have both args and literal subcommands).
        if (!spec.args().isEmpty()) {
            attachArgs(node, spec, canonicalRoot, effectivePerm, effectiveDef);
        }

        // Native literal children for discoverability/autocomplete.
        for (CommandSpec child : spec.children()) {
            node.then(buildChildLiteral(child, canonicalRoot, effectivePerm, effectiveDef));
            for (String alias : child.aliases()) {
                if (alias != null && !alias.trim().isEmpty()) {
                    node.then(buildChildLiteral(aliasChild(alias, child), canonicalRoot, effectivePerm, effectiveDef));
                }
            }
        }

        return node;
    }

    private static CommandSpec aliasChild(String alias, CommandSpec child) {
        // Reuse child metadata/handler but expose under alias literal.
        CommandSpec.Builder b = CommandSpec.builder(alias)
                .description(child.description())
                .permission(child.permission(), child.permissionDefault())
                .hidden(child.hidden())
                .async(child.async());
        if (child.playerOnly()) b.playerOnly();
        if (child.consoleOnly()) b.consoleOnly();
        for (CommandSpec gc : child.children()) b.then(gc);
        // args
        try {
            for (CommandArg arg : child.args()) b.arg(arg);
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to attach arg to alias node " + alias, t);
        }
        if (child.handler() != null) b.executes(child.handler());
        return b.build();
    }

    private LiteralArgumentBuilder<Object> buildChildLiteral(CommandSpec spec, String canonicalRoot, String parentPerm, PermissionDefault parentDef) {
        LiteralArgumentBuilder<Object> node = LiteralArgumentBuilder.<Object>literal(spec.name());
        final String effectivePerm = (spec.permission() != null && !spec.permission().trim().isEmpty()) ? spec.permission() : parentPerm;
        final PermissionDefault effectiveDef = (spec.permission() != null && !spec.permission().trim().isEmpty()) ? spec.permissionDefault() : parentDef;
        node.requires(src -> canUse(src, effectivePerm, effectiveDef));
        node.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));

        // Typed args (also for nodes that have both args and literal subcommands).
        if (!spec.args().isEmpty()) {
            attachArgs(node, spec, canonicalRoot, effectivePerm, effectiveDef);
        }

        for (CommandSpec child : spec.children()) {
            node.then(buildChildLiteral(child, canonicalRoot, effectivePerm, effectiveDef));
            for (String alias : child.aliases()) {
                if (alias != null && !alias.trim().isEmpty()) {
                    node.then(buildChildLiteral(aliasChild(alias, child), canonicalRoot, effectivePerm, effectiveDef));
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
            Logger.get("PML").warn("Failed to extract command args from input", t);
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

    private boolean canUse(Object source, String permission, PermissionDefault def) {
        try {
            CommandSender sender = new FabricCommandSender(source, permissions);
            if (permission == null || permission.trim().isEmpty()) return true;
            // Context-aware permission check (player/world)
            PermissionContext.Builder b = PermissionContext.builder(sender.nativeHandle() != null ? sender.nativeHandle() : sender)
                    .playerName(sender.name());
            if (sender.uniqueId() != null) b.playerId(sender.uniqueId());
            try {
                if (source instanceof net.minecraft.commands.CommandSourceStack) {
                    net.minecraft.server.level.ServerPlayer p = ((net.minecraft.commands.CommandSourceStack) source).getPlayer();
                    if (p != null) b.world(String.valueOf(((net.minecraft.server.level.ServerLevel) p.level()).dimension().identifier()));
                }
            } catch (Throwable t) {
                Logger.get("PML").warn("Failed to resolve player world for permission check", t);
            }
            PermissionDefault effectiveDef = def == null ? PermissionDefault.OP : def;
            if (permissions != null) {
                return permissions.check(b.build(), permission, effectiveDef);
            }
            return effectiveDef == PermissionDefault.TRUE || effectiveDef == PermissionDefault.NOT_OP;
        } catch (Throwable t) {
            Logger.get("PML").warn("Permission check failed, denying access", t);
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
            Logger.get("PML").error("Command bridge execution failed", t);
            return 0;
        }
    }

    private void attachArgs(LiteralArgumentBuilder<Object> node, CommandSpec spec, String canonicalRoot, String effectivePerm, PermissionDefault effectiveDef) {
        List<CommandArg> args = spec.args();
        if (args == null || args.isEmpty()) return;
        attachArgsChain(node, spec, canonicalRoot, args, 0, effectivePerm, effectiveDef);
    }

    private void attachArgsChain(ArgumentBuilder<Object, ?> parent, CommandSpec spec, String canonicalRoot, List<CommandArg> args, int index, String effectivePerm, PermissionDefault effectiveDef) {
        if (index >= args.size()) return;
        CommandArg a = args.get(index);
        boolean isLast = (index == args.size() - 1);
        // Brigadier word() cannot accept ':' and custom arg types need client sync.
        // Collapse non-last word-like args into a greedy tail so raw input parsing (PML) works.
        boolean forceGreedyTail = !isLast && isWordLike(a);
        RequiredArgumentBuilder<Object, ?> argNode = buildArgNode(a, isLast, forceGreedyTail);
        // Use arg-level permission if specified, otherwise inherit the command's effective permission.
        final String argPerm = (a.permission() != null && !a.permission().trim().isEmpty()) ? a.permission() : effectivePerm;
        final PermissionDefault argDef = (a.permission() != null && !a.permission().trim().isEmpty()) ? a.permissionDefault() : effectiveDef;
        argNode.requires(src -> canUse(src, argPerm, argDef));
        // For RESOURCE_ID without custom provider let Brigadier/Minecraft provide native suggestions.
        boolean usePmlSuggestions = !(a.type() == CommandArg.Type.RESOURCE_ID && a.suggestions() == null);
        if (usePmlSuggestions) {
            argNode.suggests((ctx, builder) -> suggest(ctx, canonicalRoot, builder));
        }
        // Allow executing here (PML validates required args); this also supports optional tail args.
        argNode.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));
        if (!forceGreedyTail) {
            attachArgsChain(argNode, spec, canonicalRoot, args, index + 1, effectivePerm, effectiveDef);
        }
        parent.then(argNode);
    }

    private boolean isWordLike(CommandArg arg) {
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

    private RequiredArgumentBuilder<Object, ?> buildArgNode(CommandArg arg, boolean isLast, boolean forceGreedyTail) {
        String name = arg.name();
        switch (arg.type()) {
            case INT:
                return RequiredArgumentBuilder.<Object, Integer>argument(name, IntegerArgumentType.integer());
            case LONG:
                return RequiredArgumentBuilder.<Object, Long>argument(name, com.mojang.brigadier.arguments.LongArgumentType.longArg());
            case DOUBLE:
                return RequiredArgumentBuilder.<Object, Double>argument(name, DoubleArgumentType.doubleArg());
            case BOOL:
                return RequiredArgumentBuilder.<Object, Boolean>argument(name, BoolArgumentType.bool());
            case GREEDY_STRING:
                return RequiredArgumentBuilder.<Object, String>argument(name, StringArgumentType.greedyString());
            case RESOURCE_ID:
                // Native Brigadier arg for identifiers; accepts namespace:path.
                return RequiredArgumentBuilder.<Object, net.minecraft.resources.Identifier>argument(name, IdentifierArgument.id());
            case POSITION:
                // Контекстные координатные подсказки даёт PML suggest(); токен word для совместимости с PML dispatch.
                return RequiredArgumentBuilder.<Object, String>argument(name, StringArgumentType.word());
            case BLOCK_POS:
                return RequiredArgumentBuilder.<Object, net.minecraft.commands.arguments.coordinates.Coordinates>argument(name, net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos());
            case VEC3:
                return RequiredArgumentBuilder.<Object, net.minecraft.commands.arguments.coordinates.Coordinates>argument(name, net.minecraft.commands.arguments.coordinates.Vec3Argument.vec3());
            case WORD:
            case STRING:
            case PLAYER:
            case WORLD:
            case CHOICE:
            case UUID:
            default:
                if (arg.isGreedy() || isLast || forceGreedyTail) {
                    return RequiredArgumentBuilder.<Object, String>argument(name, StringArgumentType.greedyString());
                }
                return RequiredArgumentBuilder.<Object, String>argument(name, StringArgumentType.word());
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
        } catch (Throwable t) {
            Logger.get("PML").warn("Command tab-completion failed", t);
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
