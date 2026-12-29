package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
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
import ru.pml.loader.core.PmlBuiltinCommands;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Collection;
import java.util.Optional;

/**
 * Minimal PML loader adapter for Folia/Paper 26.1.2.
 *
 * <p>Provides PML bootstrap, mod discovery/load lifecycle, mixin bootstrap hook,
 * Folia scheduler bridge/service, EventBus wiring and command dispatch.</p>
 */
public final class FoliaPmlLoaderAdapter {

    private ModLoader modLoader;
    private PlatformContext context;
    private FoliaSchedulerBridge scheduler;
    private FoliaSchedulerService schedulerService;
    private CommandService commandService;
    private FoliaNetworkService networkService;
    private PermissionService permissionService;

    public void onEnable(JavaPlugin plugin) {
        Side side = Side.SERVER;
        Path dataDir = plugin.getDataFolder().toPath();
        Path configDir = dataDir.resolve("config");
        try {
            Files.createDirectories(configDir);
        } catch (Exception e) {
            plugin.getLogger().warning("[PML] Could not create config dir: " + configDir);
        }

        Logger log = new Logger() {
            @Override
            public void debug(String message) {
                plugin.getLogger().fine(message);
            }

            @Override
            public void info(String message) {
                plugin.getLogger().info(message);
            }

            @Override
            public void warn(String message) {
                plugin.getLogger().warning(message);
            }

            @Override
            public void error(String message, Throwable cause) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, message, cause);
            }
        };

        MixinService mixinService = new ReflectiveMixinService();
        FoliaSchedulerBridge scheduler = new FoliaSchedulerBridge(plugin);
        FoliaSchedulerService schedulerService = new FoliaSchedulerService(plugin);
        EventBus eventBus = new SimpleEventBus();
        PermissionService permissionService = new FoliaPermissionService();
        this.permissionService = permissionService;
        try { permissionService.loadState(); } catch (Throwable ignored) {}
        permissionService.register(PermissionNode.of("pml.command", PermissionDefault.TRUE, "Access to base PML commands"));
        permissionService.register(PermissionNode.of("pml.command.reload", PermissionDefault.OP, "Soft-reload loaded PML mods"));
        SimpleCommandService simpleCommandService = new SimpleCommandService();
        CommandService commandService = new PermissionRegisteringCommandService(simpleCommandService, permissionService);
        this.scheduler = scheduler;
        this.schedulerService = schedulerService;
        this.commandService = commandService;
        this.permissionService = permissionService;
        PlatformContext ctx = new ContextBuilder()
                .platform("folia")
                .mcVersion("26.1.2")
                .side(side)
                .capabilities(Capabilities.builder()
                        .registerItems(false)
                        .registerBlocks(false)
                        .registerEntities(false)
                        .registerRecipes(false)
                        .clientRendering(false)
                        .regionScheduler(true)
                        .bytecodeTransform(mixinService.supported())
                        .build())
                .service(ConfigFactory.class, new FileConfigFactory(configDir, eventBus))
                .service(MixinService.class, mixinService)
                .service(EventBus.class, eventBus)
                .service(Scheduler.class, schedulerService)
                .service(CommandService.class, commandService)
                .service(ServerService.class, new FoliaServerService())
                .service(ru.pml.api.world.v1.WorldService.class, new FoliaWorldService(schedulerService))
                .service(ru.pml.api.gui.v1.MenuService.class, new FoliaMenuService(plugin))
                .service(ru.pml.api.inventory.v1.InventoryService.class, new FoliaInventoryService())
                .service(DisplayService.class, new FoliaDisplayService(plugin))
                .service(NetworkService.class, (this.networkService = new FoliaNetworkService(plugin)))
                .service(PermissionService.class, permissionService)
                .service(FoliaSchedulerBridge.class, scheduler)
                .nativeHandle(plugin)
                .build();
        this.context = ctx;
        simpleCommandService.setPlatformContext(ctx);

        log.info("[PML] Folia loader adapter bootstrap (platform=folia, mc=26.1.2, side=SERVER)");
        log.info("[PML] data dir: " + dataDir.toAbsolutePath());
        log.info("[PML] config dir: " + configDir.toAbsolutePath());

        // Optional: self-attach mixin agent (no -javaagent flag) when agent classes are on classpath.
        tryInitMixinAgent(log);
        registerBuiltinMixinConfigEarly(log);

        ModLoader loader = new ModLoader(ctx);
        this.modLoader = loader;

        registerBuiltinCommands(commandService, plugin);
        try {
            List<ModContainer> mods = new ModDiscoverer(side, log).discover(getClass().getClassLoader());
            List<String> mixinConfigs = MixinConfigRegistrar.discover(getClass().getClassLoader(), log);
            if (!mixinConfigs.isEmpty()) {
                log.info("[PML] Discovered PML mixin configs: " + mixinConfigs
                        + " (agent/native bootstrap required for runtime application)");
            }
            loader.loadAll(mods);
            loader.start();
            log.info("[PML] Loaded mods: " + loader.lastResolution().ordered().size());
            log.info("[PML] Scheduler bridge: FoliaSchedulerBridge (global/async/region/entity, cancellable tasks)");

            // Global tick event (Folia global region). Region-local ticks are intentionally not emitted.
            final EventBus bus = eventBus;
            final PlatformContext tickCtx = ctx;
            schedulerService.runGlobalRepeating(1L, 1L, new Runnable() {
                @Override
                public void run() {
                    try {
                        bus.post(new ServerEvents.Tick(tickCtx, schedulerService.currentTick()));
                    } catch (Throwable t) {
                        log.error("[PML] Tick event dispatch failed", t);
                    }
                }
            });

            // Bridge Bukkit/Paper events to PML EventBus.
            try {
                plugin.getServer().getPluginManager().registerEvents(new FoliaPmlEventBridge(ctx), plugin);
                log.info("[PML] Registered Bukkit->PML event bridge");
            } catch (Throwable t) {
                log.error("[PML] Failed to register event bridge", t);
            }

            // Lifecycle server events (Started/Ready). ModLoader.start() already posts ServerEvents.Ready,
            // but we post both here as the adapter-level lifecycle signal (safe; listeners should be idempotent).
            try {
                bus.post(new ServerEvents.Started(ctx));
            } catch (Throwable t) {
                log.error("[PML] Failed to post ServerEvents.Started", t);
            }
            try {
                bus.post(new ServerEvents.Ready(ctx));
            } catch (Throwable t) {
                log.error("[PML] Failed to post ServerEvents.Ready", t);
            }
        } catch (Exception e) {
            log.error("[PML] Failed to discover/start mods", e);
            throw new RuntimeException("PML bootstrap failed", e);
        }
    }



    private static void registerBuiltinMixinConfigEarly(Logger log) {
        try {
            ClassLoader cl = FoliaPmlLoaderAdapter.class.getClassLoader();
            if (cl.getResource("pml-builtin.mixins.json") == null) return;
            Class<?> mixins = Class.forName("org.spongepowered.asm.mixin.Mixins");
            mixins.getMethod("addConfiguration", String.class).invoke(null, "pml-builtin.mixins.json");
            log.info("[PML] Registered builtin mixin config (early): pml-builtin.mixins.json");
        } catch (Throwable t) {
            // mixin not present or too late - ignore
        }
    }
    private void registerBuiltinCommands(CommandService commands, JavaPlugin plugin) {
        commands.register(PmlBuiltinCommands.root(this.context, this.modLoader, commands));
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!"pml".equalsIgnoreCase(command.getName())) return false;
        CommandService service = this.commandService;
        if (service == null) {
            sender.sendMessage("§c§lPML §8» §fcommand service not initialized");
            return true;
        }
        List<String> argList = args == null ? Collections.<String>emptyList() : Arrays.asList(args);
        return service.dispatch(new FoliaCommandSender(sender, permissionService), label == null ? command.getName() : label, argList);
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!"pml".equalsIgnoreCase(command.getName())) return Collections.emptyList();
        CommandService service = this.commandService;
        if (service == null) return Collections.emptyList();
        List<String> argList = args == null ? Collections.<String>emptyList() : Arrays.asList(args);
        return service.suggest(new FoliaCommandSender(sender, permissionService), alias == null ? command.getName() : alias, argList);
    }

    private static void tryInitMixinAgent(Logger log) {
        try {
            PmlAgentInvoker.init();
            log.info("[PML] Mixin agent initIfNeeded() invoked (no -javaagent path)");
        } catch (NoClassDefFoundError e) {
            // agent not on classpath - ok
        } catch (Throwable t) {
            log.warn("[PML] Mixin agent initIfNeeded() failed: " + t);
        }
    }

    private static final class PmlAgentInvoker {
        private static void init() {
            ru.pml.loader.agent.PmlAgent.initIfNeeded();
        }
    }


    public void onDisable() {
        try { if (permissionService != null) permissionService.saveState(); } catch (Throwable ignored) {}
        FoliaNetworkService ns = this.networkService;
        if (ns != null) {
            try { ns.shutdown(); } catch (Throwable ignored) {}
            this.networkService = null;
        }
        FoliaSchedulerBridge scheduler = this.scheduler;
        if (scheduler != null) {
            try {
                scheduler.cancelAsyncTasks();
            } catch (Throwable ignored) {
                // no-op
            }
            this.scheduler = null;
        }
        FoliaSchedulerService schedulerService = this.schedulerService;
        if (schedulerService != null) {
            try {
                schedulerService.shutdown();
            } catch (Throwable ignored) {
                // no-op
            }
            this.schedulerService = null;
        }
        ModLoader loader = this.modLoader;
        PlatformContext ctx = this.context;
        EventBus bus = (ctx != null) ? ctx.optionalService(EventBus.class).orElse(null) : null;
        if (bus != null && ctx != null) {
            try {
                bus.post(new ServerEvents.Stopping(ctx));
            } catch (Throwable ignored) {
                // no-op
            }
        }
        if (loader != null) {
            try {
                // ModLoader.shutdown() posts LifecycleEvents.Shutdown.
                loader.shutdown();
                ru.pml.loader.api.Logger.get("PML").info("Folia loader adapter shutdown complete");
            } catch (Throwable t) {
                ru.pml.loader.api.Logger.get("PML").warn("shutdown error: " + t);
            }
            this.modLoader = null;
        }
        if (bus != null && ctx != null) {
            try {
                bus.post(new ServerEvents.Stopped(ctx));
            } catch (Throwable ignored) {
                // no-op
            }
        }
        this.context = null;
        this.commandService = null;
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
        @Override public Collection<CommandSpec> commands() { return delegate.commands(); }
        @Override public Optional<CommandSpec> get(String name) { return delegate.get(name); }
        @Override public boolean dispatch(ru.pml.api.command.v1.CommandSender sender, String label, List<String> args) { return delegate.dispatch(sender, label, args); }
        @Override public List<String> suggest(ru.pml.api.command.v1.CommandSender sender, String label, List<String> args) { return delegate.suggest(sender, label, args); }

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
