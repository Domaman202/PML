package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.lifecycle.v1.CommandEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
import ru.pml.api.lifecycle.v1.PlayerEvents;
import ru.pml.api.lifecycle.v1.ServerEvents;
import ru.pml.api.mixin.v1.MixinService;
import ru.pml.api.mixin.v1.MixinSpec;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.network.v1.NetworkService;
import ru.pml.core.command.v1.SimpleCommandService;
import ru.pml.core.config.v1.FileConfigFactory;
import ru.pml.core.json.ModDiscoverer;
import ru.pml.core.lifecycle.v1.SimpleEventBus;
import ru.pml.core.mixin.v1.MixinConfigRegistrar;
import ru.pml.core.mixin.v1.ReflectiveMixinService;
import ru.pml.loader.api.Capabilities;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.meta.ModMetadata;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.Side;
import ru.pml.loader.core.ContextBuilder;
import ru.pml.loader.core.ModLoader;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Минимальный bootstrap PML на Fabric 26.1.2.
 */
public final class FabricPmlLoaderAdapter {

    private static volatile FabricPmlLoaderAdapter INSTANCE;

    private final AtomicBoolean started = new AtomicBoolean(false);
    private final AtomicBoolean stopped = new AtomicBoolean(false);

    private volatile @Nullable PlatformContext context;
    private volatile @Nullable ModLoader modLoader;
    private volatile @Nullable FabricSchedulerService schedulerService;
    private volatile @Nullable CommandService commandService;
    private volatile @Nullable net.minecraft.server.MinecraftServer mcServer;
    private volatile @Nullable FabricNetworkService networkService;

    /**
     * @return текущий адаптер (может быть {@code null} до инициализации)
     */
    public static @Nullable FabricPmlLoaderAdapter get() {
        return INSTANCE;
    }

    /**
     * @return контекст платформы (может быть {@code null} до инициализации)
     */
    public @Nullable PlatformContext context() {
        return context;
    }

    /**
     * Инициализирует PML на Fabric.
     */
    public synchronized void onInitialize() {
        if (!started.compareAndSet(false, true)) {
            return;
        }
        INSTANCE = this;

        Side side = FabricLoader.getInstance().getEnvironmentType() == net.fabricmc.api.EnvType.CLIENT
                ? Side.CLIENT : Side.SERVER;
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve("pml");

        EventBus eventBus = new SimpleEventBus();
        FabricSchedulerService schedulerService = new FabricSchedulerService();
        PermissionService permissionService = new FabricPermissionService();
        permissionService.register(PermissionNode.of("pml.command", PermissionDefault.TRUE, "Access to base PML commands"));
        permissionService.register(PermissionNode.of("pml.command.reload", PermissionDefault.OP, "Soft-reload loaded PML mods"));
        CommandService commandService = new PermissionRegisteringCommandService(new SimpleCommandService(), permissionService);
        MixinService mixinService = new ReflectiveMixinService();
        this.schedulerService = schedulerService;
        this.commandService = commandService;

        PlatformContext ctx = new ContextBuilder()
                .platform("fabric")
                .mcVersion("26.1.2")
                .side(side)
                .capabilities(Capabilities.builder()
                        .registerItems(true)
                        .registerBlocks(true)
                        .registerEntities(true)
                        .registerRecipes(true)
                        .clientRendering(side.isClient())
                        .bytecodeTransform(true) // Fabric имеет нативный Mixin
                        .build())
                .service(ConfigFactory.class, new FileConfigFactory(configDir))
                .service(MixinService.class, mixinService)
                .service(EventBus.class, eventBus)
                .service(Scheduler.class, schedulerService)
                .service(CommandService.class, commandService)
                .service(ServerService.class, new FabricServerService(() -> this.mcServer))
                .service(DisplayService.class, new FabricDisplayService())
                .service(NetworkService.class, (this.networkService = new FabricNetworkService(() -> this.mcServer)))
                .service(PermissionService.class, permissionService)
                .nativeHandle(FabricLoader.getInstance())
                .build();
        this.context = ctx;

        Logger log = Logger.of(ctx);
        registerBuiltinMixinConfigEarly(log);
        log.info("[PML] Fabric loader adapter bootstrap (platform=fabric, mc=26.1.2, side=" + side + ")");

        registerBuiltinCommands(commandService);
        new FabricCommandBridge(commandService, permissionService, ctx).register();

        ModLoader loader = new ModLoader(ctx);
        this.modLoader = loader;
        try {
            List<ModContainer> mods = new ModDiscoverer(side, log).discover(getClass().getClassLoader());
            List<String> mixinConfigs = MixinConfigRegistrar.discover(getClass().getClassLoader(), log);
            if (!mixinConfigs.isEmpty()) {
                log.info("[PML] Discovered PML mixin configs: " + mixinConfigs + " (native bootstrap plugin/agent should register them early)");
            }
            loader.loadAll(mods);
            loader.start();
            log.info("[PML] Loaded mods: " + loader.lastResolution().ordered().size());
        } catch (Exception e) {
            log.error("[PML] Failed to discover/start mods", e);
            throw new RuntimeException("PML bootstrap failed", e);
        }

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            schedulerService.onServerTick();
            try {
                eventBus.post(new ServerEvents.Tick(ctx, schedulerService.currentTick()));
            } catch (Throwable t) {
                log.error("[PML] Server tick event dispatch failed", t);
            }
        });

        try {
            net.fabricmc.api.EnvType envType = net.fabricmc.loader.api.FabricLoader.getInstance().getEnvironmentType();
            if (networkService != null) {
                if (envType == net.fabricmc.api.EnvType.SERVER) networkService.initServerSide();
                else networkService.initClientSide();
            }
        } catch (Throwable t) {
            log.warn("[PML] Network init skipped: " + t);
        }

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            this.mcServer = server;
            if (networkService != null) {
                try { networkService.initServerSide(); } catch (Throwable t) { log.warn("[PML] Network init failed: " + t); }
            }
            try {
                eventBus.post(new ServerEvents.Ready(ctx));
            } catch (Throwable t) {
                log.error("[PML] Server ready event dispatch failed", t);
            }
            try {
                eventBus.post(new ServerEvents.Started(ctx));
            } catch (Throwable t) {
                log.error("[PML] Server started event dispatch failed", t);
            }
        });

        // Server lifecycle covers dedicated server and integrated server.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            try {
                eventBus.post(new ServerEvents.Stopping(ctx));
            } catch (Throwable t) {
                log.error("[PML] Server stopping event dispatch failed", t);
            }
            shutdown();
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            try {
                eventBus.post(new ServerEvents.Stopped(ctx));
            } catch (Throwable t) {
                log.error("[PML] Server stopped event dispatch failed", t);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            try {
                ServerPlayer player = handler.getPlayer();
                eventBus.post(new PlayerEvents.Join(
                        ctx,
                        player.getUUID(),
                        player.getName().getString(),
                        player
                ));
            } catch (Throwable t) {
                log.error("[PML] Player join event dispatch failed", t);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            try {
                ServerPlayer player = handler.getPlayer();
                eventBus.post(new PlayerEvents.Quit(
                        ctx,
                        player.getUUID(),
                        player.getName().getString(),
                        player
                ));
            } catch (Throwable t) {
                log.error("[PML] Player quit event dispatch failed", t);
            }
        });

        // Chat (cancellable). Uses Fabric message API; mapped names may vary by MC version.
        try {
            ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, senderPlayer, params) -> {
                try {
                    PlayerEvents.Chat chat = new PlayerEvents.Chat(
                            ctx,
                            senderPlayer.getUUID(),
                            senderPlayer.getGameProfile().name(),
                            senderPlayer,
                            message.signedContent()
                    );
                    eventBus.post(chat);
                    return !chat.isCancelled();
                } catch (Throwable t) {
                    log.error("[PML] Chat event dispatch failed", t);
                    return true;
                }
            });
        } catch (Throwable t) {
            log.error("[PML] Failed to register chat event hook (API signature mismatch?)", t);
            // TODO: Wire PlayerEvents.Chat when Fabric ServerMessageEvents API signature is confirmed for this MC version.
        }

        try {
            ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
                try {
                    if (entity instanceof ServerPlayer player) {
                        String msg = "";
                        try { msg = damageSource.getLocalizedDeathMessage(player).getString(); } catch (Throwable ignored) {}
                        eventBus.post(new PlayerEvents.Death(ctx, player.getUUID(), player.getName().getString(), player, msg));
                    }
                } catch (Throwable t) {
                    log.error("[PML] Player death event dispatch failed", t);
                }
            });
            ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
                try {
                    eventBus.post(new PlayerEvents.Respawn(ctx, newPlayer.getUUID(), newPlayer.getName().getString(), newPlayer));
                } catch (Throwable t) {
                    log.error("[PML] Player respawn event dispatch failed", t);
                }
            });
        } catch (Throwable t) {
            log.error("[PML] Player death/respawn event registration failed", t);
        }

        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "pml-shutdown"));
    }



    private static void registerBuiltinMixinConfigEarly(Logger log) {
        try {
            ClassLoader cl = FabricPmlLoaderAdapter.class.getClassLoader();
            if (cl.getResource("pml-builtin.mixins.json") == null) return;
            Class<?> mixins = Class.forName("org.spongepowered.asm.mixin.Mixins");
            mixins.getMethod("addConfiguration", String.class).invoke(null, "pml-builtin.mixins.json");
            log.info("[PML] Registered builtin mixin config (early): pml-builtin.mixins.json");
        } catch (Throwable t) {
            // mixin not present or too late - ignore
        }
    }
    private void registerBuiltinCommands(CommandService commands) {
        commands.register(CommandSpec.builder("pml")
                .description("Pihta Mod Loader management")
                .permission("pml.command")
                .then(CommandSpec.builder("mods")
                        .description("List loaded PML mods or show mod details")
                        .permission("pml.command")
                        .arg(CommandArg.word("modId").optional().description("Mod id").suggests(c -> {
                            java.util.List<String> out = new java.util.ArrayList<String>();
                            ModLoader l = this.modLoader;
                            if (l != null) {
                                for (ModContainer mc : l.mods()) out.add(mc.metadata().id());
                            }
                            return out;
                        }))
                        .executes(ctx -> {
                            ModLoader loader = this.modLoader;
                            if (loader == null) { ctx.reply("§c§lPML §8» §floader not initialized"); return; }
                            String modId = ctx.getString("modId", null);
                            if (modId == null || modId.trim().isEmpty()) {
                                ctx.reply("§6§lPML §8» §fLoaded mods: §e" + loader.mods().size());
                                for (ModContainer c : loader.mods()) {
                                    ModMetadata m = c.metadata();
                                    String name = m.name().equals(m.id()) ? "" : " §8(" + m.name() + "§8)";
                                    ctx.reply(" §8• §a" + m.id() + " §7v" + m.version() + name);
                                }
                                return;
                            }
                            String needle = modId.trim();
                            for (ModContainer c : loader.mods()) {
                                ModMetadata m = c.metadata();
                                if (!m.id().equalsIgnoreCase(needle)) continue;
                                ctx.reply("§6§lPML §8» §fMod §a" + m.id() + " §7v" + m.version());
                                ctx.reply(" §7Name: §f" + m.name());
                                if (m.description() != null && !m.description().isEmpty()) ctx.reply(" §7Description: §f" + m.description());
                                if (m.authors() != null && !m.authors().isEmpty()) ctx.reply(" §7Authors: §f" + String.join("§7, §f", m.authors()));
                                if (m.license() != null && !m.license().isEmpty()) ctx.reply(" §7License: §f" + m.license());
                                ctx.reply(" §7Environment: §f" + m.environment());
                                ctx.reply(" §7Entrypoints: §f" + m.entrypoints().size() + " §7Mixins: §f" + m.mixins().size());
                                if (m.depends() != null && !m.depends().isEmpty()) ctx.reply(" §7Depends: §f" + m.depends());
                                if (m.conflicts() != null && !m.conflicts().isEmpty()) ctx.reply(" §7Conflicts: §f" + m.conflicts());
                                return;
                            }
                            ctx.reply("§c§lPML §8» §fMod not found: §e" + needle);
                        }).build())
                .then(CommandSpec.builder("status")
                        .description("Show PML status and diagnostics")
                        .permission("pml.command")
                        .executes(ctx -> {
                            PlatformContext c = this.context;
                            if (c == null) { ctx.reply("[PML] context not initialized"); return; }
                            ctx.reply("§6§lPML §8» §fPihta Mod Loader");
                            ctx.reply("§7Platform: §b" + c.platform() + " §7MC: §b" + c.mcVersion() + " §7Side: §b" + c.side().name());
                            ctx.reply("§7Mods: §e" + (modLoader == null ? 0 : modLoader.mods().size()) + " §7Commands: §e" + commands.commands().size());
                            ctx.reply("§7Capabilities: §fbytecodeTransform=§e" + c.capabilities().bytecodeTransform()
                                    + " §7regionScheduler=§e" + c.capabilities().regionScheduler()
                                    + " §7clientRendering=§e" + c.capabilities().clientRendering());
                            StringBuilder sv = new StringBuilder();
                            for (Class<?> t : c.services()) {
                                if (sv.length() > 0) sv.append("§8, §7");
                                sv.append(t.getSimpleName());
                            }
                            ctx.reply("§7Services (§e" + c.services().size() + "§7): §f" + (sv.length() == 0 ? "<none>" : sv.toString()));
                            ctx.reply("§7Mixin: §e" + (c.optionalService(MixinService.class).isPresent() && c.service(MixinService.class).supported() ? "supported" : "unavailable")
                                    + " §7EventBus: §e" + c.optionalService(EventBus.class).isPresent()
                                    + " §7Scheduler: §e" + c.optionalService(Scheduler.class).isPresent()
                                    + " §7Config: §e" + (c.optionalService(ConfigFactory.class).isPresent() ? c.service(ConfigFactory.class).names().size() : 0));
                            if (c.optionalService(PermissionService.class).isPresent()) {
                                PermissionService ps = c.service(PermissionService.class);
                                ctx.reply("§6§lPML §8» §fpermissions: §e" + ps.nodes().size());
                                for (PermissionNode n : ps.nodes()) {
                                    String desc = n.description() == null || n.description().isEmpty() ? "" : " §8- §7" + n.description();
                                    ctx.reply(" §8• §d" + n.node() + " §8(default=§f" + n.defaultValue() + "§8)" + desc);
                                }
                            }
                        }).build())

                .then(CommandSpec.builder("config")
                        .description("View/reload PML config files")
                        .permission("pml.command")
                        .then(CommandSpec.builder("list")
                                .description("List config files")
                                .executes(ctx -> {
                                    PlatformContext c = this.context;
                                    if (c == null || !c.optionalService(ConfigFactory.class).isPresent()) {
                                        ctx.reply("§c§lPML §8» §fConfigFactory unavailable");
                                        return;
                                    }
                                    java.util.Set<String> names = c.service(ConfigFactory.class).names();
                                    ctx.reply("§6§lPML §8» §fConfigs: §e" + names.size());
                                    for (String n : names) ctx.reply(" §8• §b" + n);
                                    if (names.isEmpty()) ctx.reply(" §8• §7(no .properties configs found)");
                                }).build())
                        .then(CommandSpec.builder("view")
                                .description("View config values")
                                .arg(CommandArg.word("name").description("Config name").suggests(c -> {
                                    java.util.List<String> out = new java.util.ArrayList<String>();
                                    PlatformContext pc = this.context;
                                    if (pc != null && pc.optionalService(ConfigFactory.class).isPresent()) out.addAll(pc.service(ConfigFactory.class).names());
                                    return out;
                                }))
                                .executes(ctx -> {
                                    PlatformContext c = this.context;
                                    if (c == null || !c.optionalService(ConfigFactory.class).isPresent()) {
                                        ctx.reply("§c§lPML §8» §fConfigFactory unavailable");
                                        return;
                                    }
                                    String name = ctx.getString("name", null);
                                    if (name == null || name.trim().isEmpty()) {
                                        ctx.reply("§c§lPML §8» §fUsage: /pml config view <name>");
                                        return;
                                    }
                                    try {
                                        ConfigFactory.Config cfg = c.service(ConfigFactory.class).config(name.trim());
                                        java.util.Map<String, String> values = cfg.values();
                                        ctx.reply("§6§lPML §8» §fConfig §e" + name.trim() + " §7(" + values.size() + " keys)");
                                        for (java.util.Map.Entry<String, String> e : values.entrySet()) {
                                            ctx.reply(" §8• §b" + e.getKey() + " §7= §f" + e.getValue());
                                        }
                                        if (values.isEmpty()) ctx.reply(" §8• §7(empty)");
                                    } catch (Throwable t) {
                                        ctx.reply("§c§lPML §8» §fConfig error: §7" + t.getMessage());
                                    }
                                }).build())
                        .then(CommandSpec.builder("reload")
                                .description("Reload config from disk")
                                .permission("pml.command.reload", PermissionDefault.OP)
                                .arg(CommandArg.word("name").description("Config name").suggests(c -> {
                                    java.util.List<String> out = new java.util.ArrayList<String>();
                                    PlatformContext pc = this.context;
                                    if (pc != null && pc.optionalService(ConfigFactory.class).isPresent()) out.addAll(pc.service(ConfigFactory.class).names());
                                    return out;
                                }))
                                .executes(ctx -> {
                                    PlatformContext c = this.context;
                                    if (c == null || !c.optionalService(ConfigFactory.class).isPresent()) {
                                        ctx.reply("§c§lPML §8» §fConfigFactory unavailable");
                                        return;
                                    }
                                    String name = ctx.getString("name", null);
                                    if (name == null || name.trim().isEmpty()) {
                                        ctx.reply("§c§lPML §8» §fUsage: /pml config reload <name>");
                                        return;
                                    }
                                    try {
                                        ConfigFactory.Config cfg = c.service(ConfigFactory.class).config(name.trim());
                                        cfg.reload();
                                        ctx.reply("§a§lPML §8» §fReloaded config §e" + name.trim() + " §7(" + cfg.values().size() + " keys)");
                                    } catch (Throwable t) {
                                        ctx.reply("§c§lPML §8» §fConfig error: §7" + t.getMessage());
                                    }
                                }).build())
                        .executes(ctx -> {
                            ctx.reply("§6§lPML §8» §fUsage: /pml config <list|view|reload> <name>");
                        })
                        .build())
                .then(CommandSpec.builder("reload")
                        .description("Soft-reload loaded PML mods (all or one mod)")
                        .permission("pml.command.reload", PermissionDefault.OP)
                        .arg(CommandArg.word("modId").optional().description("Mod id or 'all'").suggests(c -> {
                            java.util.List<String> out = new java.util.ArrayList<String>();
                            out.add("all");
                            ModLoader l = this.modLoader;
                            if (l != null) {
                                for (ModContainer mc : l.mods()) out.add(mc.metadata().id());
                            }
                            return out;
                        }))
                        .executes(ctx -> {
                            ModLoader loader = this.modLoader;
                            if (loader == null) { ctx.reply("§c§lPML §8» §floader not initialized"); return; }
                            String modId = ctx.getString("modId", null);
                            try {
                                if (modId == null || modId.trim().isEmpty() || "all".equalsIgnoreCase(modId.trim())) {
                                    loader.softReload();
                                    StringBuilder ids = new StringBuilder();
                                    for (ModContainer mc : loader.mods()) {
                                        if (ids.length() > 0) ids.append("§8, §e");
                                        ids.append(mc.metadata().id());
                                    }
                                    ctx.reply("§a§lPML §8» §fSoft reload complete §7(" + loader.mods().size() + " mods)");
                                    if (ids.length() > 0) ctx.reply("§7Reloaded: §e" + ids);
                                } else {
                                    String id = modId.trim();
                                    boolean ok = loader.softReload(id);
                                    if (ok) {
                                        String ver = "";
                                        for (ModContainer mc : loader.mods()) {
                                            if (id.equals(mc.metadata().id())) { ver = " §7v" + mc.metadata().version(); break; }
                                        }
                                        ctx.reply("§a§lPML §8» §fReloaded mod §e" + id + ver);
                                    } else {
                                        ctx.reply("§c§lPML §8» §fMod not found: §e" + id);
                                        ctx.reply("§7Use §f/pml mods §7to see loaded mod ids.");
                                    }
                                }
                            } catch (Throwable t) {
                                ctx.reply("§c§lPML §8» §fReload failed: §7" + t);
                            }
                        }).build())
                .then(CommandSpec.builder("commands")
                        .description("List registered PML root commands")
                        .permission("pml.command")
                        .executes(ctx -> {
                            ctx.reply("§6§lPML §8» §fRegistered commands:");
                            for (CommandSpec spec : commands.commands()) {
                                String desc = spec.description() == null || spec.description().trim().isEmpty() ? "" : " §8- §7" + spec.description();
                                ctx.reply(" §8• §e/" + spec.name() + desc);
                            }
                        }).build())
                .then(CommandSpec.builder("permissions")
                        .description("List registered permission nodes")
                        .permission("pml.command")
                        .arg(CommandArg.word("filter").optional().description("Node filter").suggests(c -> {
                            java.util.List<String> out = new java.util.ArrayList<String>();
                            PlatformContext pc = this.context;
                            if (pc != null && pc.optionalService(PermissionService.class).isPresent()) {
                                for (PermissionNode n : pc.service(PermissionService.class).nodes()) out.add(n.node());
                            }
                            return out;
                        }))
                        .executes(ctx -> {
                            PlatformContext c = this.context;
                            if (c == null || !c.optionalService(PermissionService.class).isPresent()) {
                                ctx.reply("§c§lPML §8» §fPermissionService unavailable");
                                return;
                            }
                            String filter = ctx.getString("filter", null);
                            PermissionService ps = c.service(PermissionService.class);
                            int shown = 0;
                            ctx.reply("§6§lPML §8» §fPermission nodes:");
                            for (PermissionNode n : ps.nodes()) {
                                if (filter != null && !filter.trim().isEmpty()) {
                                    String f = filter.trim().toLowerCase(java.util.Locale.ROOT);
                                    String nn = n.node().toLowerCase(java.util.Locale.ROOT);
                                    if (!nn.contains(f)) continue;
                                }
                                String desc = n.description() == null || n.description().isEmpty() ? "" : " §8- §7" + n.description();
                                PermissionDecision d = ps.resolve(ctx.sender(), n.node(), n.defaultValue());
                                String res = (d.allowed() ? "§aallowed" : "§cdenied") + "§7/" + d.source() + "/default=" + d.defaultValue();
                                ctx.reply(" §8• §d" + n.node() + " §8(" + res + "§8)" + desc);
                                shown++;
                            }
                            if (shown == 0) ctx.reply(" §8• §7(no matches)");
                        }).build())
                .executes(ctx -> {
                    ctx.reply("§6§lPML §8» §fИспользуй §e/pml help §fдля списка подкоманд.");
                    ctx.reply("§7Основное: §fmods§7, §fstatus§7, §fpermissions§7, §fconfig§7, §freload§7, §fcommands§7, §fhelp §8(+ подкоманды модов)");
                })
                .build());
    }

    /**
     * Останавливает PML (идемпотентно).
     */
    public synchronized void shutdown() {
        if (!started.get() || !stopped.compareAndSet(false, true)) {
            return;
        }
        PlatformContext ctx = this.context;
        ModLoader loader = this.modLoader;
        FabricSchedulerService scheduler = this.schedulerService;
        if (ctx == null || loader == null) {
            if (scheduler != null) {
                scheduler.shutdown();
                this.schedulerService = null;
            }
            return;
        }
        Logger log = Logger.of(ctx);
        try {
            // ModLoader.shutdown() posts LifecycleEvents.Shutdown.
            log.info("[PML] Shutting down mods...");
            loader.shutdown();
            log.info("[PML] Shutdown complete");
        } catch (Throwable t) {
            log.error("[PML] Shutdown failed", t);
        } finally {
            if (scheduler != null) {
                scheduler.shutdown();
                this.schedulerService = null;
            }
        }
    }

    private static final class PermissionRegisteringCommandService implements CommandService {
        private final CommandService delegate;
        private final PermissionService permissions;

        private PermissionRegisteringCommandService(CommandService delegate, PermissionService permissions) {
            this.delegate = delegate;
            this.permissions = permissions;
        }

        @Override public void register(CommandSpec command) { registerPermissions(command); delegate.register(command); }
        @Override public boolean unregister(String name) { return delegate.unregister(name); }
        @Override public java.util.Collection<CommandSpec> commands() { return delegate.commands(); }
        @Override public java.util.Optional<CommandSpec> get(String name) { return delegate.get(name); }
        @Override public boolean dispatch(CommandSender sender, String label, java.util.List<String> args) { return delegate.dispatch(sender, label, args); }
        @Override public java.util.List<String> suggest(CommandSender sender, String label, java.util.List<String> args) { return delegate.suggest(sender, label, args); }

        private void registerPermissions(CommandSpec spec) {
            if (spec == null || permissions == null) return;
            String node = spec.permission();
            if (node != null && !node.trim().isEmpty()) {
                PermissionDefault def = spec.permissionDefault() == null ? PermissionDefault.TRUE : spec.permissionDefault();
                String desc = spec.description() == null ? "" : spec.description();
                permissions.register(new PermissionNode(node, def, desc));
            }
            for (CommandSpec child : spec.children()) registerPermissions(child);
        }
    }
}
