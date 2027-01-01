package ru.pml.adapter.loader.fabric.mc_26_1_2;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import ru.pml.api.command.v1.ClientCommandService;
import ru.pml.api.command.v1.CommandSender;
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
 * Мост между PML {@code ClientCommandService} и клиентским Brigadier Fabric.
 */
final class FabricClientCommandBridge {

    private final ClientCommandService commands;
    private final PermissionService permissions;
    private final PlatformContext context;

    FabricClientCommandBridge(ClientCommandService commands, PermissionService permissions, PlatformContext context) {
        this.commands = commands;
        this.permissions = permissions;
        this.context = context;
    }

    void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> registerAll(dispatcher));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void registerAll(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (CommandSpec spec : commands.commands()) {
            dispatcher.register(buildLiteral(spec.name(), spec.name(), spec));
            for (String alias : spec.aliases()) {
                if (alias != null && !alias.trim().isEmpty()) {
                    dispatcher.register(buildLiteral(alias, spec.name(), spec));
                }
            }
        }
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> buildLiteral(String literal, String canonicalRoot, CommandSpec spec) {
        LiteralArgumentBuilder<FabricClientCommandSource> node = LiteralArgumentBuilder.<FabricClientCommandSource>literal(literal);
        final String effectivePerm = spec.permission();
        final PermissionDefault effectiveDef = spec.permissionDefault();
        node.requires(src -> canUse(src, effectivePerm, effectiveDef));

        node.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));

        if (spec.children().isEmpty() || !spec.args().isEmpty()) {
            node.then(RequiredArgumentBuilder.<FabricClientCommandSource, String>argument("args", StringArgumentType.greedyString())
                    .requires(src -> canUse(src, effectivePerm, effectiveDef))
                    .suggests((ctx, builder) -> suggest(ctx, canonicalRoot, builder))
                    .executes(ctx -> {
                        String raw = StringArgumentType.getString(ctx, "args");
                        List<String> args = FabricCommandBridge.splitArgs(raw);
                        return execute(ctx, canonicalRoot, withPathPrefix(ctx, canonicalRoot, args));
                    }));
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

    private static CommandSpec aliasChild(String alias, CommandSpec child) {
        CommandSpec.Builder b = CommandSpec.builder(alias)
                .description(child.description())
                .permission(child.permission(), child.permissionDefault())
                .hidden(child.hidden())
                .async(child.async());
        if (child.playerOnly()) b.playerOnly();
        if (child.consoleOnly()) b.consoleOnly();
        for (CommandSpec gc : child.children()) b.then(gc);
        try {
            for (CommandArg arg : child.args()) b.arg(arg);
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to attach arg to alias node " + alias, t);
        }
        if (child.handler() != null) b.executes(child.handler());
        return b.build();
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> buildChildLiteral(CommandSpec spec, String canonicalRoot, String parentPerm, PermissionDefault parentDef) {
        LiteralArgumentBuilder<FabricClientCommandSource> node = LiteralArgumentBuilder.<FabricClientCommandSource>literal(spec.name());
        final String effectivePerm = (spec.permission() != null && !spec.permission().trim().isEmpty()) ? spec.permission() : parentPerm;
        final PermissionDefault effectiveDef = (spec.permission() != null && !spec.permission().trim().isEmpty()) ? spec.permissionDefault() : parentDef;
        node.requires(src -> canUse(src, effectivePerm, effectiveDef));
        node.executes(ctx -> execute(ctx, canonicalRoot, extractArgs(ctx, canonicalRoot)));

        if (spec.children().isEmpty() || !spec.args().isEmpty()) {
            node.then(RequiredArgumentBuilder.<FabricClientCommandSource, String>argument("args", StringArgumentType.greedyString())
                    .requires(src -> canUse(src, effectivePerm, effectiveDef))
                    .suggests((ctx, builder) -> suggest(ctx, canonicalRoot, builder))
                    .executes(ctx -> {
                        String raw = StringArgumentType.getString(ctx, "args");
                        List<String> tail = FabricCommandBridge.splitArgs(raw);
                        return execute(ctx, canonicalRoot, withPathPrefix(ctx, canonicalRoot, tail));
                    }));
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

    private List<String> extractArgs(CommandContext<FabricClientCommandSource> ctx, String canonicalRoot) {
        try {
            String input = ctx.getInput();
            if (input == null) return Collections.emptyList();
            String s = input.trim();
            if (s.startsWith("/")) s = s.substring(1);
            List<String> parts = FabricCommandBridge.splitArgs(s);
            if (parts.isEmpty()) return Collections.emptyList();
            if (parts.size() == 1) return Collections.emptyList();
            return new ArrayList<String>(parts.subList(1, parts.size()));
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to extract client command args from input", t);
            return Collections.emptyList();
        }
    }

    private List<String> withPathPrefix(CommandContext<FabricClientCommandSource> ctx, String canonicalRoot, List<String> tail) {
        List<String> full = extractArgs(ctx, canonicalRoot);
        if (full.isEmpty()) return tail;
        return full;
    }

    private List<String> extractArgsForCompletion(String input) {
        if (input == null) return Collections.singletonList("");
        String s = input;
        if (s.startsWith("/")) s = s.substring(1);
        int sp = s.indexOf(' ');
        if (sp < 0) return Collections.singletonList("");
        String afterRoot = s.substring(sp + 1);
        return FabricCommandBridge.splitArgsForCompletion(afterRoot);
    }

    private boolean canUse(FabricClientCommandSource source, String permission, PermissionDefault def) {
        try {
            CommandSender sender = new FabricCommandSender(source, permissions);
            if (permission == null || permission.trim().isEmpty()) return true;
            PermissionContext.Builder b = PermissionContext.builder(sender.nativeHandle() != null ? sender.nativeHandle() : sender)
                    .playerName(sender.name());
            if (sender.uniqueId() != null) b.playerId(sender.uniqueId());
            PermissionDefault effectiveDef = def == null ? PermissionDefault.OP : def;
            if (permissions != null) {
                return permissions.check(b.build(), permission, effectiveDef);
            }
            // No permission service: respect declared default.
            return effectiveDef == PermissionDefault.TRUE
                    || effectiveDef == PermissionDefault.NOT_OP;
        } catch (Throwable t) {
            Logger.get("PML").warn("Client permission check failed, denying access", t);
            return false;
        }
    }

    private int execute(CommandContext<FabricClientCommandSource> ctx, String commandName, List<String> args) {
        try {
            CommandSender sender = new FabricCommandSender(ctx.getSource(), permissions);
            String line = commandName + (args == null || args.isEmpty() ? "" : " " + String.join(" ", args));
            if (context != null) {
                EventBus bus = context.optionalService(EventBus.class).orElse(null);
                if (bus != null) {
                    CommandEvents.Dispatch ev = new CommandEvents.Dispatch(context, ctx.getSource(), sender.name(), line);
                    bus.post(ev);
                    if (ev.isCancelled()) return 0;
                    if (ev.commandLine() != null && !ev.commandLine().equals(line)) {
                        List<String> parts = FabricCommandBridge.splitArgs(ev.commandLine());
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

    private CompletableFuture<Suggestions> suggest(CommandContext<FabricClientCommandSource> ctx, String commandName, SuggestionsBuilder builder) {
        try {
            CommandSender sender = new FabricCommandSender(ctx.getSource(), permissions);
            String input = ctx.getInput();
            List<String> args = extractArgsForCompletion(input);
            List<String> suggestions = commands.suggest(sender, commandName, args);
            for (String s : suggestions) {
                if (s != null) builder.suggest(s);
            }
        } catch (Throwable t) {
            Logger.get("PML").warn("Client command tab-completion failed", t);
        }
        return builder.buildFuture();
    }
}
