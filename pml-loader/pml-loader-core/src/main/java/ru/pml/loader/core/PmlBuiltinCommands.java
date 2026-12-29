package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.mixin.v1.MixinService;
import ru.pml.api.network.v1.NetworkCapabilities;
import ru.pml.api.network.v1.NetworkService;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.meta.ModMetadata;
import ru.pml.loader.api.PlatformContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Built-in PML diagnostic/management command specs shared by platform loader adapters.
 */
public final class PmlBuiltinCommands {

    private PmlBuiltinCommands() {
    }

    /**
     * Builds the root {@code /pml} command with built-in subcommands.
     */
    public static @NotNull CommandSpec root(@Nullable PlatformContext context,
                                            @Nullable ModLoader modLoader,
                                            @NotNull CommandService commands) {
        return CommandSpec.builder("pml")
                .description("Управление Pihta Mod Loader")
                .permission("pml.command")
                .then(mods(modLoader))
                .then(status(context, modLoader, commands))
                .then(network(context))
                .then(config(context))
                .then(reload(modLoader))
                .then(commands(commands))
                .then(permissionManage(context))
                .then(help())
                .executes(ctx -> {
                    ctx.reply("§6§lPML §8» §fИспользуй §e/pml help §fдля списка подкоманд.");
                    ctx.reply("§7Основное: §fmods§7, §fstatus§7, §fnetwork§7, §fpermissions§7, §fconfig§7, §freload§7, §fcommands§7, §fhelp §8(+ подкоманды модов)");
                })
                .build();
    }

    public static @NotNull CommandSpec mods(@Nullable ModLoader modLoader) {
        return CommandSpec.builder("mods")
                .description("Список загруженных PML-модов или детали мода")
                .permission("pml.command")
                .arg(CommandArg.word("modId").optional().description("ID мода").suggests(c -> {
                    List<String> out = new ArrayList<String>();
                    if (modLoader != null) {
                        for (ModContainer mc : modLoader.mods()) out.add(mc.metadata().id());
                    }
                    return out;
                }))
                .executes(ctx -> {
                    if (modLoader == null) { ctx.reply("§c§lPML §8» §fзагрузчик не инициализирован"); return; }
                    String modId = ctx.getString("modId", null);
                    if (modId == null || modId.trim().isEmpty()) {
                        ctx.reply("§6§lPML §8» §fЗагружено модов: §e" + modLoader.mods().size());
                        for (ModContainer c : modLoader.mods()) {
                            ModMetadata m = c.metadata();
                            String name = m.name().equals(m.id()) ? "" : " §8(" + m.name() + "§8)";
                            ctx.reply(" §8• §a" + m.id() + " §7v" + m.version() + name);
                        }
                        return;
                    }
                    String needle = modId.trim();
                    for (ModContainer c : modLoader.mods()) {
                        ModMetadata m = c.metadata();
                        if (!m.id().equalsIgnoreCase(needle)) continue;
                        ctx.reply("§6§lPML §8» §fMod §a" + m.id() + " §7v" + m.version());
                        ctx.reply(" §7Название: §f" + m.name());
                        if (m.description() != null && !m.description().isEmpty()) ctx.reply(" §7Описание: §f" + m.description());
                        if (m.authors() != null && !m.authors().isEmpty()) ctx.reply(" §7Авторы: §f" + join(m.authors(), "§7, §f"));
                        if (m.license() != null && !m.license().isEmpty()) ctx.reply(" §7Лицензия: §f" + m.license());
                        ctx.reply(" §7Окружение: §f" + m.environment());
                        ctx.reply(" §7Точки входа: §f" + m.entrypoints().size() + " §7Миксины: §f" + m.mixins().size());
                        if (m.depends() != null && !m.depends().isEmpty()) ctx.reply(" §7Зависимости: §f" + m.depends());
                        if (m.conflicts() != null && !m.conflicts().isEmpty()) ctx.reply(" §7Конфликты: §f" + m.conflicts());
                        return;
                    }
                    ctx.reply("§c§lPML §8» §fМод не найден: §e" + needle);
                }).build();
    }

    /**
     * Creates built-in {@code /pml status} command spec.
     */
    public static @NotNull CommandSpec status(@Nullable PlatformContext context,
                                              @Nullable ModLoader modLoader,
                                              @NotNull CommandService commands) {
        return CommandSpec.builder("status")
                .description("Показать статус и диагностику PML")
                .permission("pml.command")
                .executes(ctx -> {
                    PlatformContext c = context;
                    if (c == null) { ctx.reply("§c§lPML §8» §cконтекст не инициализирован"); return; }
                    ctx.reply("§d§lPML §8» §fPihta Mod Loader");
                    ctx.reply("§8• §7Платформа: §b" + c.platform() + " §8| §7MC: §b" + c.mcVersion() + " §8| §7Сторона: §b" + c.side().name());
                    ctx.reply("§8• §7Моды: §a" + (modLoader == null ? 0 : modLoader.mods().size()) + " §8| §7Команды: §a" + commands.commands().size());
                    ctx.reply("§8• §7Возможности: §fbytecodeTransform " + bool(c.capabilities().bytecodeTransform())
                            + " §8| §fregionScheduler " + bool(c.capabilities().regionScheduler())
                            + " §8| §fclientRendering " + bool(c.capabilities().clientRendering()));
                    StringBuilder sv = new StringBuilder();
                    for (Class<?> t : c.services()) {
                        if (sv.length() > 0) sv.append("§8, §f");
                        sv.append(t.getSimpleName());
                    }
                    ctx.reply("§8• §7Сервисы §8(§a" + c.services().size() + "§8)§7: §f" + (sv.length() == 0 ? "§8<нет>" : sv.toString()));
                    boolean mixin = c.optionalService(MixinService.class).isPresent() && c.service(MixinService.class).supported();
                    boolean eventBus = c.optionalService(EventBus.class).isPresent();
                    boolean scheduler = c.optionalService(Scheduler.class).isPresent();
                    int configCount = c.optionalService(ConfigFactory.class).isPresent() ? c.service(ConfigFactory.class).names().size() : 0;
                    ctx.reply("§8• §7Mixin " + bool(mixin)
                            + " §8| §7EventBus " + bool(eventBus)
                            + " §8| §7Scheduler " + bool(scheduler)
                            + " §8| §7Конфиги: §a" + configCount);
                    if (c.optionalService(PermissionService.class).isPresent()) {
                        PermissionService ps = c.service(PermissionService.class);
                        ctx.reply("§d§lPML §8» §7Права §8(§a" + ps.nodes().size() + "§8)");
                        for (PermissionNode n : ps.nodes()) {
                            String desc = n.description() == null || n.description().isEmpty() ? "" : " §8- §7" + n.description();
                            ctx.reply(" §8• §b" + n.node() + " §8(§7по умолч.: §f" + n.defaultValue() + "§8)" + desc);
                        }
                    }
                })
                .build();
    }

    /**
     * Creates built-in {@code /pml network} command spec.
     */
    public static @NotNull CommandSpec network(@Nullable PlatformContext context) {
        return CommandSpec.builder("network")
                .description("Показать состояние network handshake/capabilities PML")
                .permission("pml.command")
                .executes(ctx -> {
                    PlatformContext c = context;
                    if (c == null) { ctx.reply("§c[PML] контекст не инициализирован"); return; }
                    NetworkService net = c.optionalService(NetworkService.class).orElse(null);
                    if (net == null) {
                        ctx.reply("§c[PML] §fСервис сети недоступен");
                        return;
                    }
                    NetworkCapabilities local = net.localCapabilities();
                    ctx.reply("§6§lPML §8» §fСеть");
                    ctx.reply(" §7локально: §ev" + local.protocolVersion() + " §7возможности=§f" + local.capabilities());

                    Object senderHandle = ctx.sender().nativeHandle() != null ? ctx.sender().nativeHandle() : ctx.sender();
                    java.util.Optional<NetworkCapabilities> peerCaps = net.peerCapabilities(senderHandle);
                    ctx.reply(" §7пир(" + ctx.senderName() + "): §f" + (peerCaps.isPresent()
                            ? "v" + peerCaps.get().protocolVersion() + " возможности=" + peerCaps.get().capabilities()
                            : "§8<нет handshake>"));
                })
                .build();
    }

    /**
     * Builds the client-oriented {@code /pml-client} root command.
     */
    public static @NotNull CommandSpec clientRoot(@Nullable PlatformContext context) {
        return clientRoot(context, null);
    }

    /**
     * Builds the client-oriented {@code /pml-client} root command.
     */
    public static @NotNull CommandSpec clientRoot(@Nullable PlatformContext context,
                                                  @Nullable ModLoader modLoader) {
        return CommandSpec.builder("pml-client")
                .description("Клиентские команды PML")
                .permission("pml.command")
                .then(clientStatus(context, modLoader))
                .then(clientNetwork(context))
                .then(clientHelp())
                .executes(ctx -> {
                    ctx.reply("§6§lPML Client §8» §fИспользуй §e/pml-client help §fдля списка подкоманд.");
                    ctx.reply("§7Основное: §fstatus§7, §fnetwork§7, §fhelp");
                })
                .build();
    }

    /**
     * Creates built-in {@code /pml-client network} command spec.
     */
    public static @NotNull CommandSpec clientNetwork(@Nullable PlatformContext context) {
        return CommandSpec.builder("network")
                .description("Показать состояние клиентского network handshake/capabilities PML")
                .permission("pml.command")
                .executes(ctx -> {
                    PlatformContext c = context;
                    if (c == null) { ctx.reply("§c[PML] контекст не инициализирован"); return; }
                    NetworkService net = c.optionalService(NetworkService.class).orElse(null);
                    if (net == null) {
                        ctx.reply("§c[PML] §fСервис сети недоступен");
                        return;
                    }
                    NetworkCapabilities local = net.localCapabilities();
                    ctx.reply("§6§lPML Client §8» §fСеть");
                    ctx.reply(" §7локально: §ev" + local.protocolVersion() + " §7возможности=§f" + local.capabilities());

                    java.util.Optional<NetworkCapabilities> serverCaps = net.serverCapabilities();
                    ctx.reply(" §7сервер: §f" + (serverCaps.isPresent()
                            ? "v" + serverCaps.get().protocolVersion() + " возможности=" + serverCaps.get().capabilities()
                            : "§8<нет handshake>"));

                    Object senderHandle = ctx.sender().nativeHandle() != null ? ctx.sender().nativeHandle() : ctx.sender();
                    java.util.Optional<NetworkCapabilities> peerCaps = net.peerCapabilities(senderHandle);
                    if (peerCaps.isPresent()) {
                        ctx.reply(" §7пир(" + ctx.senderName() + "): §f"
                                + "v" + peerCaps.get().protocolVersion() + " возможности=" + peerCaps.get().capabilities());
                    }
                })
                .build();
    }

    public static @NotNull CommandSpec config(@Nullable PlatformContext context) {
        return CommandSpec.builder("config")
                .description("Просмотр/перезагрузка конфигов PML")
                .permission("pml.command")
                .then(CommandSpec.builder("list")
                        .description("Список конфигов")
                        .executes(ctx -> {
                            PlatformContext c = context;
                            if (c == null || !c.optionalService(ConfigFactory.class).isPresent()) {
                                ctx.reply("§c§lPML §8» §fConfigFactory недоступен");
                                return;
                            }
                            Set<String> names = c.service(ConfigFactory.class).names();
                            ctx.reply("§6§lPML §8» §fConfigs: §e" + names.size());
                            for (String n : names) ctx.reply(" §8• §b" + n);
                            if (names.isEmpty()) ctx.reply(" §8• §7(.properties конфиги не найдены)");
                        }).build())
                .then(CommandSpec.builder("view")
                        .description("Просмотр значений конфига")
                        .arg(CommandArg.word("name").description("Имя конфига").suggests(c -> {
                            List<String> out = new ArrayList<String>();
                            PlatformContext pc = context;
                            if (pc != null && pc.optionalService(ConfigFactory.class).isPresent()) out.addAll(pc.service(ConfigFactory.class).names());
                            return out;
                        }))
                        .executes(ctx -> {
                            PlatformContext c = context;
                            if (c == null || !c.optionalService(ConfigFactory.class).isPresent()) {
                                ctx.reply("§c§lPML §8» §fConfigFactory недоступен");
                                return;
                            }
                            String name = ctx.getString("name", null);
                            if (name == null || name.trim().isEmpty()) {
                                ctx.reply("§c§lPML §8» §fИспользование: /pml config view <имя>");
                                return;
                            }
                            try {
                                ConfigFactory.Config cfg = c.service(ConfigFactory.class).config(name.trim());
                                Map<String, String> values = cfg.values();
                                ctx.reply("§6§lPML §8» §fКонфиг §e" + name.trim() + " §7(" + values.size() + " ключей)");
                                for (Map.Entry<String, String> e : values.entrySet()) {
                                    ctx.reply(" §8• §b" + e.getKey() + " §7= §f" + e.getValue());
                                }
                                if (values.isEmpty()) ctx.reply(" §8• §7(пусто)");
                            } catch (Throwable t) {
                                ctx.reply("§c§lPML §8» §fОшибка конфига: §7" + t.getMessage());
                            }
                        }).build())
                .then(CommandSpec.builder("reload")
                        .description("Перезагрузить конфиг с диска")
                        .permission("pml.command.reload", PermissionDefault.OP)
                        .arg(CommandArg.word("name").description("Имя конфига").suggests(c -> {
                            List<String> out = new ArrayList<String>();
                            PlatformContext pc = context;
                            if (pc != null && pc.optionalService(ConfigFactory.class).isPresent()) out.addAll(pc.service(ConfigFactory.class).names());
                            return out;
                        }))
                        .executes(ctx -> {
                            PlatformContext c = context;
                            if (c == null || !c.optionalService(ConfigFactory.class).isPresent()) {
                                ctx.reply("§c§lPML §8» §fConfigFactory недоступен");
                                return;
                            }
                            String name = ctx.getString("name", null);
                            if (name == null || name.trim().isEmpty()) {
                                ctx.reply("§c§lPML §8» §fИспользование: /pml config reload <имя>");
                                return;
                            }
                            try {
                                ConfigFactory.Config cfg = c.service(ConfigFactory.class).config(name.trim());
                                cfg.reload();
                                ctx.reply("§a§lPML §8» §fКонфиг перезагружен: §e" + name.trim() + " §7(" + cfg.values().size() + " ключей)");
                            } catch (Throwable t) {
                                ctx.reply("§c§lPML §8» §fОшибка конфига: §7" + t.getMessage());
                            }
                        }).build())
                .executes(ctx -> ctx.reply("§6§lPML §8» §fИспользование: /pml config <list|view|reload> <имя>"))
                .build();
    }

    public static @NotNull CommandSpec reload(@Nullable ModLoader modLoader) {
        return CommandSpec.builder("reload")
                .description("Мягко перезагрузить загруженные PML-моды (все или один)")
                .permission("pml.command.reload", PermissionDefault.OP)
                .arg(CommandArg.word("modId").optional().description("ID мода или 'all'").suggests(c -> {
                    List<String> out = new ArrayList<String>();
                    out.add("all");
                    if (modLoader != null) {
                        for (ModContainer mc : modLoader.mods()) out.add(mc.metadata().id());
                    }
                    return out;
                }))
                .executes(ctx -> {
                    if (modLoader == null) { ctx.reply("§c§lPML §8» §fзагрузчик не инициализирован"); return; }
                    String modId = ctx.getString("modId", null);
                    try {
                        if (modId == null || modId.trim().isEmpty() || "all".equalsIgnoreCase(modId.trim())) {
                            modLoader.softReload();
                            StringBuilder ids = new StringBuilder();
                            for (ModContainer mc : modLoader.mods()) {
                                if (ids.length() > 0) ids.append("§8, §e");
                                ids.append(mc.metadata().id());
                            }
                            ctx.reply("§a§lPML §8» §fМягкая перезагрузка завершена §7(" + modLoader.mods().size() + " модов)");
                            if (ids.length() > 0) ctx.reply("§7Перезагружено: §e" + ids);
                        } else {
                            String id = modId.trim();
                            boolean ok = modLoader.softReload(id);
                            if (ok) {
                                String ver = "";
                                for (ModContainer mc : modLoader.mods()) {
                                    if (id.equals(mc.metadata().id())) { ver = " §7v" + mc.metadata().version(); break; }
                                }
                                ctx.reply("§a§lPML §8» §fМод перезагружен: §e" + id + ver);
                            } else {
                                ctx.reply("§c§lPML §8» §fМод не найден: §e" + id);
                                ctx.reply("§7Используй §f/pml mods§7, чтобы увидеть ID загруженных модов.");
                            }
                        }
                    } catch (Throwable t) {
                        ctx.reply("§c§lPML §8» §fОшибка перезагрузки: §7" + t);
                    }
                }).build();
    }

    public static @NotNull CommandSpec commands(@NotNull CommandService commands) {
        return CommandSpec.builder("commands")
                .description("Список зарегистрированных корневых команд PML")
                .permission("pml.command")
                .executes(ctx -> {
                    ctx.reply("§6§lPML §8» §fЗарегистрированные команды:");
                    for (CommandSpec spec : commands.commands()) {
                        String desc = spec.description() == null || spec.description().trim().isEmpty() ? "" : " §8- §7" + spec.description();
                        ctx.reply(" §8• §e/" + spec.name() + desc);
                    }
                }).build();
    }

    public static @NotNull CommandSpec permissionManage(@Nullable PlatformContext context) {
        return CommandSpec.builder("permission")
                .description("Управление группами прав (v2.1)")
                .permission("pml.command.permissions.manage", PermissionDefault.OP)
                .then(CommandSpec.builder("group")
                        .description("Управление группами (наследование/назначения)")
                        .then(CommandSpec.builder("assignments")
                                .description("Показать у кого какие группы")
                                .arg(CommandArg.word("filter").optional().suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) {
                                        PermissionService ps = context.service(PermissionService.class);
                                        for (ru.pml.api.permission.v1.PermissionGroup g : ps.groups()) out.add(g.name());
                                        for (java.util.Map.Entry<String, java.util.Set<String>> e : ps.assignments().entrySet()) out.add(e.getKey());
                                    }
                                    return out;
                                }))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    ps.loadState();
                                    String filter = ctx.getString("filter", null);
                                    ctx.reply("§6§lPML §8» §fНазначения групп:");
                                    int n=0;
                                    for (java.util.Map.Entry<String, java.util.Set<String>> e : ps.assignments().entrySet()) {
                                        if (filter != null && !filter.isEmpty() && !e.getKey().toLowerCase().contains(filter.toLowerCase()) && !e.getValue().toString().toLowerCase().contains(filter.toLowerCase())) continue;
                                        ctx.reply(" §8• §b" + e.getKey() + " §7-> §f" + e.getValue());
                                        n++;
                                    }
                                    if (n==0) ctx.reply(" §8• §7(пусто)");
                                    ctx.reply("§7Всего записей: §f" + n);
                                }).build())
                        .then(CommandSpec.builder("list")
                                .description("Список групп (подробно)")
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    ps.loadState();
                                    ctx.reply("§6§lPML §8» §fГруппы прав:");
                                    int n=0;
                                    for (ru.pml.api.permission.v1.PermissionGroup g : ps.groups()) {
                                        ctx.reply(" §8• §d" + g.name() + " §7parents=§f" + g.parents() + " §7perms=§f" + g.permissions().size());
                                        if (!g.parents().isEmpty()) ctx.reply("    §8inherit: §7" + g.parents());
                                        if (!g.permissions().isEmpty()) {
                                            for (java.util.Map.Entry<String, Boolean> e : g.permissions().entrySet()) {
                                                ctx.reply("    §8- §f" + e.getKey() + " §7= " + (Boolean.TRUE.equals(e.getValue()) ? "§aallow" : "§cdeny"));
                                            }
                                        } else {
                                            ctx.reply("    §8- §7(нет прямых нод)");
                                        }
                                        n++;
                                    }
                                    if (n==0) ctx.reply(" §8• §7(пусто)");
                                    ctx.reply("§7Всего групп: §f" + n);
                                }).build())
                        .then(CommandSpec.builder("create")
                                .description("Создать группу")
                                .arg(CommandArg.word("name").description("Имя группы"))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    String name = ctx.getString("name");
                                    for (ru.pml.api.permission.v1.PermissionGroup g : ps.groups()) {
                                        if (g.name().equalsIgnoreCase(name)) { ctx.reply("§eГруппа уже существует: §f" + g.name()); return; }
                                    }
                                    ps.defineGroup(ru.pml.api.permission.v1.PermissionGroup.builder(name).build());
                                    ctx.reply("§aГруппа создана: §f" + name);
                                }).build())
                        .then(CommandSpec.builder("inherit")
                                .description("Наследовать группу")
                                .arg(CommandArg.word("name").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (ru.pml.api.permission.v1.PermissionGroup g : context.service(PermissionService.class).groups()) out.add(g.name());
                                    return out;
                                }))
                                .arg(CommandArg.word("parent").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (ru.pml.api.permission.v1.PermissionGroup g : context.service(PermissionService.class).groups()) out.add(g.name());
                                    return out;
                                }))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    String name = ctx.getString("name"); String parent = ctx.getString("parent");
                                    ru.pml.api.permission.v1.PermissionGroup existing = null;
                                    for (ru.pml.api.permission.v1.PermissionGroup g : ps.groups()) if (g.name().equalsIgnoreCase(name)) { existing = g; break; }
                                    ru.pml.api.permission.v1.PermissionGroup.Builder b = ru.pml.api.permission.v1.PermissionGroup.builder(name);
                                    if (existing != null) {
                                        for (String p : existing.parents()) b.parent(p);
                                        for (java.util.Map.Entry<String, Boolean> e : existing.permissions().entrySet()) { if (Boolean.TRUE.equals(e.getValue())) b.allow(e.getKey()); else b.deny(e.getKey()); }
                                    }
                                    b.parent(parent);
                                    ps.defineGroup(b.build());
                                    ctx.reply("§aГруппа §f" + name + " §aнаследует §f" + parent);
                                }).build())
                        .then(CommandSpec.builder("grant")
                                .description("Выдать/запретить ноду группе")
                                .arg(CommandArg.word("name").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (ru.pml.api.permission.v1.PermissionGroup g : context.service(PermissionService.class).groups()) out.add(g.name());
                                    return out;
                                }))
                                .arg(CommandArg.word("node").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (PermissionNode n : context.service(PermissionService.class).nodes()) out.add(n.node());
                                    return out;
                                }))
                                .arg(CommandArg.bool("value").optional())
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    String name = ctx.getString("name"); String node = ctx.getString("node"); boolean value = ctx.getBool("value", true);
                                    ru.pml.api.permission.v1.PermissionGroup existing = null;
                                    for (ru.pml.api.permission.v1.PermissionGroup g : ps.groups()) if (g.name().equalsIgnoreCase(name)) { existing = g; break; }
                                    ru.pml.api.permission.v1.PermissionGroup.Builder b = ru.pml.api.permission.v1.PermissionGroup.builder(name);
                                    if (existing != null) {
                                        for (String p : existing.parents()) b.parent(p);
                                        for (java.util.Map.Entry<String, Boolean> e : existing.permissions().entrySet()) { if (Boolean.TRUE.equals(e.getValue())) b.allow(e.getKey()); else b.deny(e.getKey()); }
                                    }
                                    if (value) b.allow(node); else b.deny(node);
                                    ps.defineGroup(b.build());
                                    ctx.reply("§aГруппа §f" + name + " §a<- §f" + node + "=" + value);
                                }).build())
                        .then(CommandSpec.builder("revoke")
                                .description("Убрать ноду из группы")
                                .arg(CommandArg.word("name").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (ru.pml.api.permission.v1.PermissionGroup g : context.service(PermissionService.class).groups()) out.add(g.name());
                                    return out;
                                }))
                                .arg(CommandArg.word("node").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (PermissionNode n : context.service(PermissionService.class).nodes()) out.add(n.node());
                                    return out;
                                }))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    String name = ctx.getString("name"); String node = ctx.getString("node");
                                    ru.pml.api.permission.v1.PermissionGroup existing = null;
                                    for (ru.pml.api.permission.v1.PermissionGroup g : ps.groups()) if (g.name().equalsIgnoreCase(name)) { existing = g; break; }
                                    if (existing == null) { ctx.reply("§cГруппа не найдена: " + name); return; }
                                    ru.pml.api.permission.v1.PermissionGroup.Builder b = ru.pml.api.permission.v1.PermissionGroup.builder(name);
                                    for (String p : existing.parents()) b.parent(p);
                                    for (java.util.Map.Entry<String, Boolean> e : existing.permissions().entrySet()) {
                                        if (e.getKey().equalsIgnoreCase(node)) continue;
                                        if (Boolean.TRUE.equals(e.getValue())) b.allow(e.getKey()); else b.deny(e.getKey());
                                    }
                                    ps.defineGroup(b.build());
                                    ctx.reply("§aУдалено §f" + node + " §aиз §f" + name);
                                }).build())
                        .then(CommandSpec.builder("assign")
                                .description("Назначить группу игроку/субъекту")
                                .arg(CommandArg.word("subject").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(ru.pml.api.server.v1.ServerService.class).isPresent()) {
                                        for (Object o : context.service(ru.pml.api.server.v1.ServerService.class).onlinePlayers()) { if (o instanceof ru.pml.api.server.v1.PlayerAudience) out.add(((ru.pml.api.server.v1.PlayerAudience)o).name()); }
                                    }
                                    return out;
                                }))
                                .arg(CommandArg.word("group").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (ru.pml.api.permission.v1.PermissionGroup g : context.service(PermissionService.class).groups()) out.add(g.name());
                                    return out;
                                }))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    context.service(PermissionService.class).assignGroup(ctx.getString("subject"), ctx.getString("group"));
                                    ctx.reply("§aНазначено: §f" + ctx.getString("subject") + " §7-> §f" + ctx.getString("group"));
                                }).build())
                        .then(CommandSpec.builder("unassign")
                                .description("Снять группу с игрока/субъекта")
                                .arg(CommandArg.word("subject").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(ru.pml.api.server.v1.ServerService.class).isPresent()) {
                                        for (Object o : context.service(ru.pml.api.server.v1.ServerService.class).onlinePlayers()) { if (o instanceof ru.pml.api.server.v1.PlayerAudience) out.add(((ru.pml.api.server.v1.PlayerAudience)o).name()); }
                                    }
                                    return out;
                                }))
                                .arg(CommandArg.word("group").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (ru.pml.api.permission.v1.PermissionGroup g : context.service(PermissionService.class).groups()) out.add(g.name());
                                    return out;
                                }))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    context.service(PermissionService.class).unassignGroup(ctx.getString("subject"), ctx.getString("group"));
                                    ctx.reply("§aСнято: §f" + ctx.getString("subject") + " §7-> §f" + ctx.getString("group"));
                                }).build())
                        .then(CommandSpec.builder("delete")
                                .description("Удалить группу")
                                .arg(CommandArg.word("name").suggests(c -> {
                                    List<String> out = new ArrayList<String>();
                                    if (context != null && context.optionalService(PermissionService.class).isPresent()) for (ru.pml.api.permission.v1.PermissionGroup g : context.service(PermissionService.class).groups()) out.add(g.name());
                                    return out;
                                }))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    String name = ctx.getString("name");
                                    context.service(PermissionService.class).removeGroup(name);
                                    ctx.reply("§aГруппа удалена: §f" + name);
                                }).build())
                        .build())
                .then(CommandSpec.builder("node")
                        .description("Просмотр permission-нод")
                        .then(CommandSpec.builder("list")
                                .description("Список нод (с решением/trace)")
                                .arg(CommandArg.word("filter").optional())
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    String filter = ctx.getString("filter", null);
                                    ru.pml.api.permission.v1.PermissionContext pctx = ru.pml.api.permission.v1.PermissionContext.builder(ctx.sender().nativeHandle() != null ? ctx.sender().nativeHandle() : ctx.sender())
                                            .playerName(ctx.sender().name())
                                            .playerId(ctx.sender().uniqueId())
                                            .build();
                                    ctx.reply("§6§lPML §8» §fPermission-ноды" + (filter != null && !filter.isEmpty() ? " §7(filter=" + filter + ")" : "") + ":");
                                    int n=0;
                                    for (PermissionNode node : ps.nodes()) {
                                        if (filter != null && !filter.isEmpty() && !node.node().toLowerCase().contains(filter.toLowerCase())) continue;
                                        PermissionDecision d = ps.resolve(pctx, node.node(), node.defaultValue());
                                        String state = d.allowed() ? "§aALLOW" : "§cDENY";
                                        String desc = (node.description() == null || node.description().isEmpty()) ? "" : " §8- §7" + node.description();
                                        ctx.reply(" §8• §d" + node.node() + " §7[" + node.defaultValue() + "] " + state + " §7src=§f" + d.source() + desc);
                                        ctx.reply("    §8trace: §7" + d.trace());
                                        n++; if (n>=30) { ctx.reply(" §8• §7... (ограничено 30)"); break; }
                                    }
                                    if (n==0) ctx.reply(" §8• §7(пусто)");
                                    ctx.reply("§7Всего показано: §f" + n);
                                }).build())
                        .then(CommandSpec.builder("info")
                                .description("Решение/trace по ноде")
                                .arg(CommandArg.word("node"))
                                .executes(ctx -> {
                                    if (context == null || !context.optionalService(PermissionService.class).isPresent()) { ctx.reply("§cСервис прав недоступен"); return; }
                                    PermissionService ps = context.service(PermissionService.class);
                                    String nodeName = ctx.getString("node");
                                    ru.pml.api.permission.v1.PermissionContext pctx = ru.pml.api.permission.v1.PermissionContext.builder(ctx.sender().nativeHandle() != null ? ctx.sender().nativeHandle() : ctx.sender())
                                            .playerName(ctx.sender().name())
                                            .playerId(ctx.sender().uniqueId())
                                            .build();
                                    PermissionDecision d = ps.resolve(pctx, nodeName, ru.pml.api.permission.v1.PermissionDefault.OP);
                                    ctx.reply("§6§lPML §8» §f" + nodeName);
                                    ctx.reply(" §7result=§f" + (d.allowed()?"allow":"deny") + " §7reason=§f" + d.reason() + " §7default=§f" + d.defaultValue());
                                    ctx.reply(" §7trace=§f" + d.trace());
                                }).build())
                        .build())
                .build();
    }

    public static @NotNull CommandSpec permissions(@Nullable PlatformContext context) {
        return CommandSpec.builder("permissions")
                .description("Список зарегистрированных permission-нод")
                .permission("pml.command")
                .arg(CommandArg.word("filter").optional().description("Фильтр нод").suggests(c -> {
                    List<String> out = new ArrayList<String>();
                    PlatformContext pc = context;
                    if (pc != null && pc.optionalService(PermissionService.class).isPresent()) {
                        for (PermissionNode n : pc.service(PermissionService.class).nodes()) out.add(n.node());
                    }
                    return out;
                }))
                .executes(ctx -> {
                    PlatformContext c = context;
                    if (c == null || !c.optionalService(PermissionService.class).isPresent()) {
                        ctx.reply("§c§lPML §8» §fСервис прав недоступен");
                        return;
                    }
                    String filter = ctx.getString("filter", null);
                    PermissionService ps = c.service(PermissionService.class);
                    int shown = 0;
                    ctx.reply("§6§lPML §8» §fPermission nodes:");
                    for (PermissionNode n : ps.nodes()) {
                        if (filter != null && !filter.trim().isEmpty()) {
                            String f = filter.trim().toLowerCase(Locale.ROOT);
                            String nn = n.node().toLowerCase(Locale.ROOT);
                            if (!nn.contains(f)) continue;
                        }
                        String desc = n.description() == null || n.description().isEmpty() ? "" : " §8- §7" + n.description();
                        ru.pml.api.permission.v1.PermissionContext pctx = ru.pml.api.permission.v1.PermissionContext.builder(ctx.sender().nativeHandle() != null ? ctx.sender().nativeHandle() : ctx.sender())
                                .playerName(ctx.senderName())
                                .playerId(ctx.sender().uniqueId())
                                .build();
                        PermissionDecision d = ps.resolve(pctx, n.node(), n.defaultValue());
                        String res = (d.allowed() ? "§aразрешено" : "§cзапрещено") + "§7, причина=§f" + d.reason() + "§7, default=§f" + d.defaultValue();
                        String trace = (d.trace() == null || d.trace().isEmpty()) ? "" : " §8trace=" + d.trace();
                        ctx.reply(" §8• §d" + n.node() + " §8(" + res + "§8)" + desc + trace);
                        shown++;
                    }
                    if (shown == 0) ctx.reply(" §8• §7(no matches)");
                }).build();
    }

    public static @NotNull CommandSpec help() {
        return CommandSpec.builder("help")
                .description("Показать справку по командам PML")
                .permission("pml.command")
                .executes(ctx -> {
                    ctx.reply("§6§lPML §8» §fСправка по командам PML");
                    ctx.reply(" §e/pml mods [modId] §8- §7список модов / инфо о моде");
                    ctx.reply(" §e/pml status §8- §7статус и диагностика");
                    ctx.reply(" §e/pml network §8- §7состояние сети/handshake");
                    ctx.reply(" §e/pml config <list|view|reload> ... §8- §7конфиги");
                    ctx.reply(" §e/pml reload [modId|all] §8- §7мягкая перезагрузка модов");
                    ctx.reply(" §e/pml commands §8- §7зарегистрированные root-команды");
                    ctx.reply(" §e/pml permissions [filter] §8- §7permission-ноды");
                    ctx.reply(" §e/pml help §8- §7эта справка");
                    ctx.reply(" §7Подкоманды модов также доступны как §f/pml <name>§7.");
                }).build();
    }

    /**
     * Creates built-in {@code /pml-client status} command spec.
     */
    public static @NotNull CommandSpec clientStatus(@Nullable PlatformContext context,
                                                    @Nullable ModLoader modLoader) {
        return CommandSpec.builder("status")
                .description("Показать клиентский статус и диагностику PML")
                .permission("pml.command")
                .executes(ctx -> {
                    PlatformContext c = context;
                    if (c == null) { ctx.reply("§c§lPML §8» §cконтекст не инициализирован"); return; }
                    ctx.reply("§d§lPML Client §8» §fPihta Mod Loader");
                    ctx.reply("§8• §7Платформа: §b" + c.platform() + " §8| §7MC: §b" + c.mcVersion() + " §8| §7Сторона: §b" + c.side().name());
                    ctx.reply("§8• §7Моды: §a" + (modLoader == null ? 0 : modLoader.mods().size()));
                    ctx.reply("§8• §7Возможности: §fbytecodeTransform " + bool(c.capabilities().bytecodeTransform())
                            + " §8| §fregionScheduler " + bool(c.capabilities().regionScheduler())
                            + " §8| §fclientRendering " + bool(c.capabilities().clientRendering()));
                    StringBuilder sv = new StringBuilder();
                    for (Class<?> t : c.services()) {
                        if (sv.length() > 0) sv.append("§8, §f");
                        sv.append(t.getSimpleName());
                    }
                    ctx.reply("§8• §7Сервисы §8(§a" + c.services().size() + "§8)§7: §f" + (sv.length() == 0 ? "§8<нет>" : sv.toString()));
                    NetworkService net = c.optionalService(NetworkService.class).orElse(null);
                    if (net != null) {
                        NetworkCapabilities local = net.localCapabilities();
                        java.util.Optional<NetworkCapabilities> serverCaps = net.serverCapabilities();
                        ctx.reply("§8• §7Сеть: §fлокально §av" + local.protocolVersion()
                                + " §8| §7сервер: " + (serverCaps.isPresent() ? "§av" + serverCaps.get().protocolVersion() : "§c<нет handshake>"));
                    }
                })
                .build();
    }

    public static @NotNull CommandSpec clientHelp() {
        return CommandSpec.builder("help")
                .description("Показать справку по клиентским командам PML")
                .permission("pml.command")
                .executes(ctx -> {
                    ctx.reply("§6§lPML Client §8» §fСправка по клиентским командам PML");
                    ctx.reply(" §e/pml-client status §8- §7статус и диагностика клиента");
                    ctx.reply(" §e/pml-client network §8- §7состояние клиентской сети/handshake");
                    ctx.reply(" §e/pml-client help §8- §7эта справка");
                }).build();
    }

    private static @NotNull String bool(boolean value) {
        return value ? "§a✔" : "§c✘";
    }

    private static @NotNull String join(@NotNull java.util.Collection<String> parts, @NotNull String sep) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(p);
        }
        return sb.toString();
    }
}
