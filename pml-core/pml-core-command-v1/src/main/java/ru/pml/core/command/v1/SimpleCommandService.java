package ru.pml.core.command.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandContext;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.command.v1.CommandMessages;
import ru.pml.api.command.v1.SuggestionContext;
import ru.pml.api.permission.v1.PermissionContext;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import ru.pml.loader.api.PlatformContext;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.world.v1.WorldService;
import java.util.Arrays;
import ru.pml.api.server.v1.Position;

/**
 * Portable command dispatcher with help and tab-completion.
 */
public final class SimpleCommandService implements CommandService {

    private final Map<String, CommandSpec> byName = new LinkedHashMap<String, CommandSpec>();
    private final List<CommandSpec> roots = new ArrayList<CommandSpec>();
    private final Object lock = new Object();
    private volatile PlatformContext platformContext;
    private final CommandMessages messages = new CommandMessages();

    public SimpleCommandService() { this(null); }
    public SimpleCommandService(PlatformContext platformContext) { this.platformContext = platformContext; }

    /** Устанавливает контекст платформы (для подсказок PLAYER/WORLD). */
    public void setPlatformContext(PlatformContext platformContext) { this.platformContext = platformContext; }

    @Override
    public void register(@NotNull CommandSpec command) {
        if (command == null) throw new IllegalArgumentException("command must not be null");
        synchronized (lock) {
            unregisterLocked(command.name());
            roots.add(command);
            index(command.name(), command);
            for (String a : command.aliases()) index(a, command);
        }
    }

    @Override
    public boolean unregister(@NotNull String name) {
        if (name == null) return false;
        synchronized (lock) {
            return unregisterLocked(name);
        }
    }

    private boolean unregisterLocked(String name) {
        CommandSpec existing = byName.get(norm(name));
        if (existing == null) return false;
        roots.remove(existing);
        List<String> keys = new ArrayList<String>();
        for (Map.Entry<String, CommandSpec> e : byName.entrySet()) {
            if (e.getValue() == existing) keys.add(e.getKey());
        }
        for (String k : keys) byName.remove(k);
        return true;
    }

    private void index(String name, CommandSpec command) {
        if (name == null) return;
        String k = norm(name);
        if (k.isEmpty()) return;
        byName.put(k, command);
    }

    @Override
    public @NotNull Collection<CommandSpec> commands() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<CommandSpec>(roots));
        }
    }

    @Override
    public @NotNull Optional<CommandSpec> get(@NotNull String name) {
        synchronized (lock) {
            return Optional.ofNullable(byName.get(norm(name)));
        }
    }

    @Override
    public boolean dispatch(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) {
        if (sender == null) throw new IllegalArgumentException("sender must not be null");
        if (label == null) throw new IllegalArgumentException("label must not be null");
        List<String> safeArgs = safeArgs(args);
        CommandSpec root;
        synchronized (lock) {
            root = byName.get(norm(label));
        }
        if (root == null) {
            // Try to treat label as command name when dispatcher is called generically.
            if (!safeArgs.isEmpty()) {
                synchronized (lock) { root = byName.get(norm(label)); }
            }
            if (root == null) return false;
        }
        if (root.playerOnly() && !sender.isPlayer()) {
            sender.sendMessage("§cЭту команду может использовать только игрок.");
            return true;
        }
        if (root.consoleOnly() && !sender.isConsole()) {
            sender.sendMessage("§c" + messages.format("command.error.console_only", java.util.Collections.<String,String>emptyMap(), "Эту команду может выполнять только консоль."));
            return true;
        }

        Match match = resolve(root, safeArgs);
        CommandSpec target = match.command;
        List<String> tail = match.remaining;
        // debug dispatch trace (disabled by default)
        // Logger.stdout().debug("dispatch label=" + label + " args=" + safeArgs + " target=" + (target == null ? "null" : target.name()) + " handler=" + (target == null ? "null" : target.handler()) + " tail=" + tail + " children=" + target.children().size());

        // Проверяем права по всему пути (root -> ... -> target) до help/dispatch.
        {
            CommandSpec cursor = root;
            if (!hasPermission(sender, cursor)) {
                Map<String,String> a = new LinkedHashMap<String,String>();
                a.put("node", String.valueOf(cursor.permission()));
                sender.sendMessage("§c" + messages.format("command.error.no_permission", a, "Нет прав: " + cursor.permission()));
                return true;
            }
            for (String seg : match.path) {
                CommandSpec next = cursor.child(seg);
                if (next == null) break;
                cursor = next;
                if (!hasPermission(sender, cursor)) {
                    Map<String,String> a = new LinkedHashMap<String,String>();
                    a.put("node", String.valueOf(cursor.permission()));
                    sender.sendMessage("§c" + messages.format("command.error.no_permission", a, "Нет прав: " + cursor.permission()));
                    return true;
                }
            }
        }

        // Built-in help
        if (!tail.isEmpty() && isHelpToken(tail.get(0))) {
            // /cmd help <subcommand>
            if (tail.size() > 1 && !target.children().isEmpty()) {
                CommandSpec helpTarget = target.child(tail.get(1));
                if (helpTarget != null) {
                    List<String> helpPath = new ArrayList<String>(match.path);
                    helpPath.add(helpTarget.name());
                    sendHelp(sender, label, helpPath, helpTarget);
                    return true;
                }
            }
            sendHelp(sender, label, match.path, target);
            return true;
        }

        // Unknown subcommand (when command group has children but token didn't match any child)
        if (!target.children().isEmpty() && !tail.isEmpty() && target.child(tail.get(0)) == null) {
            // If command also accepts positional args, prefer handler; otherwise treat as unknown subcommand.
            if (target.args().isEmpty()) {
                sender.sendMessage("§cНеизвестная подкоманда: §f" + tail.get(0));
                sendHelpHint(sender, label, match.path, target);
                return true;
            }
        }

        if (target.handler() == null) {
            if (!target.children().isEmpty()) {
                if (!tail.isEmpty()) {
                    sender.sendMessage("§cНеизвестная подкоманда: §f" + tail.get(0));
                    sendHelpHint(sender, label, match.path, target);
                    return true;
                }
                sendHelp(sender, label, match.path, target);
                return true;
            }
            sendHelp(sender, label, match.path, target);
            return true;
        }

        if (target.playerOnly() && !sender.isPlayer()) {
            sender.sendMessage("§cЭту команду может использовать только игрок.");
            return true;
        }
        if (target.consoleOnly() && !sender.isConsole()) {
            sender.sendMessage("§cЭту команду может выполнять только консоль.");
            return true;
        }

        ParseArgsResult parsed = parseArgs(target.args(), tail);
        if (parsed.error != null) {
            sender.sendMessage("§c" + parsed.error);
            Map<String,String> ua = new LinkedHashMap<String,String>();
            ua.put("usage", usage(target, label, match.path));
            sender.sendMessage("§7" + messages.format("command.usage", ua, "Использование: " + usage(target, label, match.path)));
            sendHelpHint(sender, label, match.path, target);
            return true;
        }
        // Per-arg requirements (playerOnly/consoleOnly/permission)
        for (int i = 0; i < target.args().size(); i++) {
            CommandArg arg = target.args().get(i);
            if (arg == null) continue;
            if (!parsed.parsedByIndex.containsKey(i)) continue; // optional arg not provided
            if (arg.isPlayerOnly() && !sender.isPlayer()) {
                Map<String,String> a = new LinkedHashMap<String,String>();
                a.put("arg", arg.name());
                sender.sendMessage("§c" + messages.format("command.error.arg_player_only", a, "Аргумент '" + arg.name() + "' доступен только игроку."));
                return true;
            }
            if (arg.isConsoleOnly() && !sender.isConsole()) {
                Map<String,String> a = new LinkedHashMap<String,String>();
                a.put("arg", arg.name());
                sender.sendMessage("§c" + messages.format("command.error.arg_console_only", a, "Аргумент '" + arg.name() + "' доступен только консоли."));
                return true;
            }
            if (arg.permission() != null && !hasPermission(sender, arg.permission(), arg.permissionDefault())) {
                sender.sendMessage("§cНет прав для аргумента '" + arg.name() + "': " + arg.permission());
                return true;
            }
        }

        CommandContext ctx = new SimpleCommandContext(sender, label, match.path, tail, parsed.parsedByName, parsed.parsedByIndex);
        if (target.async()) {
            final CommandSpec asyncTarget = target;
            CompletableFuture.runAsync(() -> {
                try {
                    asyncTarget.handler().execute(ctx);
                } catch (Throwable t) {
                    t.printStackTrace();
                    try {
                        Map<String,String> a = new LinkedHashMap<String,String>();
                        a.put("reason", safeMessage(t));
                        sender.sendMessage("§c" + messages.format("command.error.execution", a, "Ошибка выполнения команды: " + safeMessage(t)));
                    } catch (Throwable ignored) {}
                }
            });
            return true;
        }
        try {
            target.handler().execute(ctx);
        } catch (Exception e) {
            e.printStackTrace();
            Map<String,String> a = new LinkedHashMap<String,String>();
            a.put("reason", safeMessage(e));
            sender.sendMessage("§c" + messages.format("command.error.execution", a, "Ошибка выполнения команды: " + safeMessage(e)));
        } catch (Throwable t) {
            t.printStackTrace();
            Map<String,String> a = new LinkedHashMap<String,String>();
            a.put("reason", String.valueOf(t));
            sender.sendMessage("§c" + messages.format("command.error.execution", a, "Ошибка выполнения команды: " + String.valueOf(t)));
        }
        return true;
    }

    @Override
    public @NotNull List<String> suggest(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) {
        if (sender == null || label == null) return Collections.emptyList();
        List<String> safeArgs = safeArgs(args);
        CommandSpec root;
        synchronized (lock) {
            root = byName.get(norm(label));
        }
        if (root == null) {
            // Suggest root command names when label is empty/unknown context.
            return suggestRoots(sender, label == null ? "" : label);
        }
        if (!hasPermission(sender, root)) return Collections.emptyList();

        // If completing first token, also include children.
        String prefix = safeArgs.isEmpty() ? "" : safeArgs.get(safeArgs.size() - 1);
        List<String> tokens = safeArgs.isEmpty() ? Collections.<String>emptyList() : safeArgs.subList(0, safeArgs.size() - 1);

        Match match = resolve(root, tokens);
        CommandSpec target = match.command;
        List<String> remaining = match.remaining;

        Set<String> out = new LinkedHashSet<String>();

        // Effective permission for current target (inherit from parents) + enforce each node on path.
        String targetPerm = root.permission();
        PermissionDefault targetPermDefault = root.permissionDefault();
        {
            CommandSpec cursor = root;
            if (!hasPermission(sender, cursor)) return Collections.emptyList();
            if (cursor.permission() != null && !cursor.permission().trim().isEmpty()) {
                targetPerm = cursor.permission();
                targetPermDefault = cursor.permissionDefault();
            }
            for (String seg : match.path) {
                CommandSpec next = cursor.child(seg);
                if (next == null) break;
                cursor = next;
                if (!hasPermission(sender, cursor)) return Collections.emptyList();
                if (cursor.permission() != null && !cursor.permission().trim().isEmpty()) {
                    targetPerm = cursor.permission();
                    targetPermDefault = cursor.permissionDefault();
                }
            }
        }

        // Suggest child subcommands at current position (when no positional args consumed yet)
        if (remaining.isEmpty()) {
            for (CommandSpec child : target.children()) {
                if (child.hidden()) continue;
                String childPerm = (child.permission() != null && !child.permission().trim().isEmpty()) ? child.permission() : targetPerm;
                PermissionDefault childPermDefault = (child.permission() != null && !child.permission().trim().isEmpty()) ? child.permissionDefault() : targetPermDefault;
                if (!hasPermission(sender, childPerm, childPermDefault)) continue;
                addIfStarts(out, child.name(), prefix);
                for (String a : child.aliases()) addIfStarts(out, a, prefix);
            }
            // built-in help
            addIfStarts(out, "help", prefix);
        }

        // Suggest args for the target command if user is in its arg area (or it has no children matching)
        if (target.handler() != null && hasPermission(sender, target)) {
            int argIndex = resolveArgIndex(target.args(), remaining.size());
            if (argIndex >= 0 && argIndex < target.args().size()) {
                CommandArg arg = target.args().get(argIndex);
                if ((arg.isPlayerOnly() && !sender.isPlayer()) || (arg.isConsoleOnly() && !sender.isConsole()) || (arg.permission() != null && !hasPermission(sender, arg.permission(), arg.permissionDefault()))) {
                    return Collections.emptyList();
                }
                SuggestionContext ctx = new SimpleSuggestionContext(sender, label, match.path, appendToken(remaining, prefix), remaining, prefix, argIndex, arg);
                List<String> sug = arg.suggest(ctx);
                if ((sug == null || sug.isEmpty()) && arg.suggestions() == null) {
                    sug = defaultSuggestions(arg, sender);
                }
                if (sug == null || sug.isEmpty()) {
                    // Show arg name hint when user hasn't started typing a value.
                    if (prefix == null || prefix.isEmpty()) {
                        sug = Collections.singletonList(arg.usageToken());
                    } else {
                        sug = Collections.emptyList();
                    }
                }
                for (String s : sug) addIfStarts(out, s, prefix);
            } else if (argIndex == 0 && target.args().isEmpty() && !target.children().isEmpty()) {
                // nothing
            }
        }

        // If no child suggestions and target has handler but no arg suggestions, suggest nothing.
        // Also if user typed unknown partial subcommand, out already contains filtered child names.

        // Fallback: if resolving consumed into a child but remaining has tokens beyond args, no suggestions.
        return new ArrayList<String>(out);
    }

    /**
     * Определяет индекс аргумента спецификации для текущей позиции автодополнения.
     * Учитывает arity (например BLOCK_POS/VEC3 занимают 3 токена) и greedy-аргументы.
     */
    private static int resolveArgIndex(List<CommandArg> specArgs, int tokenIndex) {
        if (specArgs == null || specArgs.isEmpty()) return tokenIndex;
        int cursor = 0;
        for (int i = 0; i < specArgs.size(); i++) {
            CommandArg a = specArgs.get(i);
            if (a == null) continue;
            if (a.isGreedy()) {
                return i;
            }
            int arity = Math.max(1, a.arity());
            int next = cursor + arity;
            if (tokenIndex < next) return i;
            cursor = next;
        }
        return specArgs.size(); // beyond defined args
    }

    private @NotNull List<String> defaultSuggestions(@NotNull CommandArg arg, @NotNull CommandSender sender) {
        CommandArg.Type type = arg.type();
        PlatformContext ctx = this.platformContext;
        if (type == CommandArg.Type.POSITION) {
            // Brigadier-style/contextual coordinate hints (Folia/Fabric parity через PML suggest path).
            List<String> out = new ArrayList<String>();
            out.add("~");
            out.add("~ ~ ~");
            out.add("0");
            try {
                if (ctx != null && sender.uniqueId() != null) {
                    ServerService ss = ctx.optionalService(ServerService.class).orElse(null);
                    if (ss != null) {
                        Optional<? extends Audience> p = ss.player(sender.uniqueId());
                        if (p != null && p.isPresent() && p.get() instanceof PlayerAudience) {
                            Optional<Position> pos = ((PlayerAudience) p.get()).position();
                            if (pos.isPresent()) {
                                Position pp = pos.get();
                                out.add(String.valueOf((int) Math.floor(pp.x())));
                                out.add(String.valueOf((int) Math.floor(pp.x())) + " " + String.valueOf((int) Math.floor(pp.y())) + " " + String.valueOf((int) Math.floor(pp.z())));
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {}
            return out;
        }
        if (type == CommandArg.Type.RESOURCE_ID) {
            // Contextual resource-id hints; native Brigadier id suggestions are used on Fabric when no custom provider.
            List<String> out = new ArrayList<String>();
            out.add("minecraft:");
            out.add("minecraft:stone");
            out.add("minecraft:diamond");
            out.add("minecraft:apple");
            out.add("minecraft:iron_ingot");
            out.add("minecraft:oak_log");
            return out;
        }
        if (type == CommandArg.Type.BOOL) {
            return Arrays.asList("true", "false");
        }
        if (ctx == null) return Collections.emptyList();
        try {
            if (type == CommandArg.Type.PLAYER) {
                ServerService ss = ctx.optionalService(ServerService.class).orElse(null);
                if (ss == null) return Collections.emptyList();
                List<String> out = new ArrayList<String>();
                for (Audience a : ss.onlinePlayers()) out.add(a.name());
                return out;
            }
            if (type == CommandArg.Type.WORLD) {
                WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                if (ws == null) return Collections.emptyList();
                List<String> out = new ArrayList<String>();
                for (Identifier w : ws.worlds()) out.add(String.valueOf(w));
                return out;
            }
        } catch (Throwable ignored) {}
        return Collections.emptyList();
    }

    private List<String> suggestRoots(CommandSender sender, String prefix) {
        Set<String> out = new LinkedHashSet<String>();
        synchronized (lock) {
            for (CommandSpec cmd : roots) {
                if (cmd.hidden()) continue;
                if (!hasPermission(sender, cmd)) continue;
                addIfStarts(out, cmd.name(), prefix);
                for (String a : cmd.aliases()) addIfStarts(out, a, prefix);
            }
        }
        return new ArrayList<String>(out);
    }

    private static void addIfStarts(Set<String> out, String value, String prefix) {
        if (value == null) return;
        if (prefix == null || prefix.isEmpty() || value.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
            out.add(value);
        }
    }

    private boolean hasPermission(CommandSender sender, String permission) {
        return hasPermission(sender, permission, PermissionDefault.OP);
    }

    private boolean hasPermission(CommandSender sender, CommandSpec spec) {
        if (spec == null) return true;
        return hasPermission(sender, spec.permission(), spec.permissionDefault());
    }

    private boolean hasPermission(CommandSender sender, String permission, PermissionDefault def) {
        if (permission == null || permission.trim().isEmpty()) return true;
        PermissionDefault effectiveDef = def == null ? PermissionDefault.OP : def;
        PlatformContext ctx = this.platformContext;
        if (ctx != null) {
            PermissionService ps = ctx.optionalService(PermissionService.class).orElse(null);
            if (ps != null) {
                PermissionContext pctx = buildPermissionContext(sender);
                return ps.check(pctx, permission, effectiveDef);
            }
        }
        return sender.hasPermission(permission, effectiveDef);
    }

    private @NotNull PermissionContext buildPermissionContext(CommandSender sender) {
        PermissionContext.Builder b = PermissionContext.builder(sender.nativeHandle() != null ? sender.nativeHandle() : sender)
                .playerName(sender.name());
        if (sender.uniqueId() != null) b.playerId(sender.uniqueId());
        PlatformContext ctx = this.platformContext;
        if (ctx != null && sender.uniqueId() != null) {
            try {
                ServerService ss = ctx.optionalService(ServerService.class).orElse(null);
                if (ss != null) {
                    Optional<? extends Audience> p = ss.player(sender.uniqueId());
                    if (p != null && p.isPresent() && p.get() instanceof PlayerAudience) {
                        ((PlayerAudience) p.get()).worldName().map(String::valueOf).ifPresent(b::world);
                    }
                }
            } catch (Throwable ignored) {}
        }
        return b.build();
    }

    private static boolean isHelpToken(String token) {
        if (token == null) return false;
        String t = token.trim().toLowerCase(Locale.ROOT);
        return "help".equals(t) || "?".equals(t) || "--help".equals(t) || "-h".equals(t);
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static List<String> safeArgs(List<String> args) {
        if (args == null || args.isEmpty()) return Collections.emptyList();
        List<String> out = new ArrayList<String>(args.size());
        for (String a : args) out.add(a == null ? "" : a);
        return out;
    }

    private static List<String> appendToken(List<String> base, String token) {
        List<String> out = new ArrayList<String>(base.size() + 1);
        out.addAll(base);
        out.add(token == null ? "" : token);
        return out;
    }

    private static String safeMessage(Throwable t) {
        if (t == null) return "unknown";
        String m = t.getMessage();
        if (m == null || m.trim().isEmpty()) return t.getClass().getSimpleName();
        return m;
    }

    private static ParseArgsResult parseArgs(List<CommandArg> specArgs, List<String> tail) {
        Map<String, Object> byName = new LinkedHashMap<String, Object>();
        Map<Integer, Object> byIndex = new LinkedHashMap<Integer, Object>();

        if (specArgs == null || specArgs.isEmpty()) {
            if (tail != null && !tail.isEmpty()) {
                return ParseArgsResult.fail("Слишком много аргументов: команда не принимает аргументы (лишнее: '" + tail.get(0) + "').");
            }
            return ParseArgsResult.ok(byName, byIndex);
        }

        int tokenIndex = 0;
        for (int i = 0; i < specArgs.size(); i++) {
            CommandArg spec = specArgs.get(i);
            if (spec == null) continue;

            if (spec.isGreedy()) {
                if (tokenIndex >= tail.size()) {
                    if (spec.isRequired()) {
                        return ParseArgsResult.fail("Недостаточно аргументов: отсутствует аргумент '" + spec.name() + "'.");
                    }
                    break;
                }
                String joined = joinTokens(tail, tokenIndex);
                CommandArg.ParseResult pr = spec.parse(joined);
                if (!pr.isSuccess()) {
                    return ParseArgsResult.fail(typeError(spec, joined, pr.error()));
                }
                byName.put(spec.name(), pr.value());
                byIndex.put(i, pr.value());
                tokenIndex = tail.size();
                break;
            }

            if (tokenIndex >= tail.size()) {
                if (spec.isRequired()) {
                    return ParseArgsResult.fail("Недостаточно аргументов: отсутствует аргумент '" + spec.name() + "'.");
                }
                continue;
            }

            int arity = Math.max(1, spec.arity());
            if (tokenIndex + arity > tail.size()) {
                if (spec.isRequired()) {
                    return ParseArgsResult.fail("Недостаточно аргументов: аргумент '" + spec.name() + "' требует " + arity + " токен(ов).");
                }
                break;
            }
            String raw = (arity == 1) ? tail.get(tokenIndex) : joinTokens(tail.subList(tokenIndex, tokenIndex + arity), 0);
            tokenIndex += arity;
            CommandArg.ParseResult pr = spec.parse(raw);
            if (!pr.isSuccess()) {
                return ParseArgsResult.fail(typeError(spec, raw, pr.error()));
            }
            byName.put(spec.name(), pr.value());
            byIndex.put(i, pr.value());
        }

        if (tokenIndex < tail.size()) {
            String extra = tail.get(tokenIndex);
            if (specArgs.isEmpty()) {
                return ParseArgsResult.fail("Слишком много аргументов: команда не принимает аргументы (лишнее: '" + extra + "').");
            }
            return ParseArgsResult.fail("Слишком много аргументов: неожиданный '" + extra + "'.");
        }
        return ParseArgsResult.ok(byName, byIndex);
    }

    private static String typeError(CommandArg spec, String raw, String detail) {
        String expected = spec.type() == null ? "значение" : spec.type().displayName();
        String reason = (detail == null || detail.trim().isEmpty()) ? ("ожидалось " + expected) : detail;
        return "Неверный аргумент '" + spec.name() + "': '" + raw + "' (" + reason + ").";
    }

    private static String joinTokens(List<String> tokens, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < tokens.size(); i++) {
            if (i > start) sb.append(' ');
            sb.append(tokens.get(i));
        }
        return sb.toString();
    }

    private Match resolve(CommandSpec root, List<String> args) {
        CommandSpec current = root;
        List<String> path = new ArrayList<String>();
        int i = 0;
        while (i < args.size()) {
            String token = args.get(i);
            CommandSpec child = current.child(token);
            if (child == null) break;
            if (!hasPermissionDummySafe(child)) {
                // permission checked later during help/exec; but keep traversal
            }
            path.add(child.name());
            current = child;
            i++;
            // If this child has no children and has handler, remaining are args for it.
            if (current.children().isEmpty()) break;
            // If next token is help, stop here.
            if (i < args.size() && isHelpToken(args.get(i))) break;
            // Continue to allow deeper subcommands.
        }
        List<String> remaining = new ArrayList<String>();
        for (int j = i; j < args.size(); j++) remaining.add(args.get(j));
        return new Match(current, path, remaining);
    }

    private static boolean hasPermissionDummySafe(CommandSpec spec) {
        return spec != null;
    }

    private void sendHelp(CommandSender sender, String label, List<String> path, CommandSpec cmd) {
        String full = joinPath(label, path);
        sender.sendMessage("§6§l" + full + "§r" + (cmd.description().isEmpty() ? "" : " §7- §f" + cmd.description()));
        Map<String,String> ua = new LinkedHashMap<String,String>();
        ua.put("usage", cmd.usage(full));
        sender.sendMessage("§7" + messages.format("command.usage", ua, "Использование: " + cmd.usage(full)));
        if (!cmd.aliases().isEmpty()) {
            sender.sendMessage("§7Алиасы: §f" + join(cmd.aliases(), ", "));
        }
        if (!cmd.args().isEmpty()) {
            sender.sendMessage("§7Аргументы:");
            for (CommandArg arg : cmd.args()) {
                String type = arg.type() == null ? "" : " §8[" + arg.type().displayName() + "]";
                String desc = arg.description() == null || arg.description().trim().isEmpty() ? "" : " §7- §f" + arg.description();
                sender.sendMessage("  §e" + arg.usageToken() + type + desc);
            }
        }
        if (!cmd.children().isEmpty()) {
            sender.sendMessage("§7Подкоманды:");
            for (CommandSpec child : cmd.children()) {
                if (child.hidden()) continue;
                if (!hasPermission(sender, child)) continue;
                String desc = child.description() == null || child.description().trim().isEmpty() ? "" : " §7- §f" + child.description();
                sender.sendMessage("  §e" + child.name() + formatAliases(child.aliases()) + desc);
            }
            sender.sendMessage("§7Подсказка: §f/" + full + " help");
        }
    }

    private static String formatAliases(List<String> aliases) {
        if (aliases == null || aliases.isEmpty()) return "";
        return " §8(" + join(aliases, ", ") + ")";
    }

    private static String usage(CommandSpec cmd, String label, List<String> path) {
        return cmd.usage(joinPath(label, path));
    }

    private static void sendHelpHint(CommandSender sender, String label, List<String> path, CommandSpec cmd) {
        if (sender == null || cmd == null) return;
        sender.sendMessage("§7Подсказка: §f/" + joinPath(label, path) + " help");
    }

    private static String joinPath(String label, List<String> path) {
        StringBuilder sb = new StringBuilder();
        sb.append(label == null ? "" : label);
        if (path != null) {
            for (String p : path) {
                if (p == null || p.trim().isEmpty()) continue;
                sb.append(' ').append(p);
            }
        }
        return sb.toString();
    }

    private static String join(List<String> items, String sep) {
        StringBuilder sb = new StringBuilder();
        if (items == null) return "";
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(items.get(i));
        }
        return sb.toString();
    }

    private static final class Match {
        final CommandSpec command;
        final List<String> path;
        final List<String> remaining;
        Match(CommandSpec command, List<String> path, List<String> remaining) {
            this.command = command;
            this.path = path;
            this.remaining = remaining;
        }
    }

    private static final class SimpleSuggestionContext implements SuggestionContext {
        private final SimpleCommandContext delegate;
        private final List<String> previousArgs;
        private final String prefix;
        private final int argIndex;
        private final CommandArg<?> arg;

        SimpleSuggestionContext(CommandSender sender, String label, List<String> path, List<String> args,
                                List<String> previousArgs, String prefix, int argIndex, CommandArg<?> arg) {
            this.delegate = new SimpleCommandContext(sender, label, path, args, Collections.<String, Object>emptyMap(), Collections.<Integer, Object>emptyMap());
            this.previousArgs = previousArgs == null ? Collections.<String>emptyList() : Collections.unmodifiableList(new ArrayList<String>(previousArgs));
            this.prefix = prefix == null ? "" : prefix;
            this.argIndex = argIndex;
            this.arg = arg;
        }

        @Override public int argIndex() { return argIndex; }
        @Override public @NotNull String prefix() { return prefix; }
        @Override public @NotNull List<String> previousArgs() { return previousArgs; }
        @Override public @NotNull CommandArg<?> arg() { return arg; }

        @Override public @NotNull CommandSender sender() { return delegate.sender(); }
        @Override public @NotNull String label() { return delegate.label(); }
        @Override public @NotNull List<String> path() { return delegate.path(); }
        @Override public @NotNull List<String> args() { return delegate.args(); }
        @Override public @NotNull String rawArgs() { return delegate.rawArgs(); }
        @Override public @NotNull Map<String, Object> parsed() { return delegate.parsed(); }
    }

    private static final class ParseArgsResult {
        final Map<String, Object> parsedByName;
        final Map<Integer, Object> parsedByIndex;
        final String error;

        private ParseArgsResult(Map<String, Object> parsedByName, Map<Integer, Object> parsedByIndex, String error) {
            this.parsedByName = parsedByName;
            this.parsedByIndex = parsedByIndex;
            this.error = error;
        }

        static ParseArgsResult ok(Map<String, Object> byName, Map<Integer, Object> byIndex) {
            return new ParseArgsResult(byName, byIndex, null);
        }

        static ParseArgsResult fail(String error) {
            return new ParseArgsResult(Collections.<String, Object>emptyMap(), Collections.<Integer, Object>emptyMap(), error);
        }
    }

    private static final class SimpleCommandContext implements CommandContext {
        private final CommandSender sender;
        private final String label;
        private final List<String> path;
        private final List<String> args;
        private final String rawArgs;
        private final Map<String, Object> parsedByName;
        private final Map<Integer, Object> parsedByIndex;

        private SimpleCommandContext(CommandSender sender, String label, List<String> path, List<String> args,
                                     Map<String, Object> parsedByName, Map<Integer, Object> parsedByIndex) {
            this.sender = sender;
            this.label = label;
            this.path = Collections.unmodifiableList(new ArrayList<String>(path));
            this.args = Collections.unmodifiableList(new ArrayList<String>(args));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < args.size(); i++) {
                if (i > 0) sb.append(' ');
                sb.append(args.get(i));
            }
            this.rawArgs = sb.toString();
            this.parsedByName = parsedByName == null ? Collections.<String, Object>emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<String, Object>(parsedByName));
            this.parsedByIndex = parsedByIndex == null ? Collections.<Integer, Object>emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<Integer, Object>(parsedByIndex));
        }

        @Override public @NotNull CommandSender sender() { return sender; }
        @Override public @NotNull String label() { return label; }
        @Override public @NotNull List<String> path() { return path; }
        @Override public @NotNull List<String> args() { return args; }
        @Override public @NotNull String rawArgs() { return rawArgs; }
        @Override public @NotNull Map<String, Object> parsed() { return parsedByName; }

        @Override
        public Object get(int index) {
            if (parsedByIndex.containsKey(Integer.valueOf(index))) {
                return parsedByIndex.get(Integer.valueOf(index));
            }
            return CommandContext.super.get(index);
        }
    }
}
