package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.data.v1.DataService;
import ru.pml.api.capability.v1.CapabilityService;
import ru.pml.core.data.v1.FileDataService;
import ru.pml.core.capability.v1.SimpleCapabilityService;
import ru.pml.loader.api.Logger;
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
import ru.pml.core.command.v1.PermissionRegisteringCommandService;
import ru.pml.core.config.v1.FileConfigFactory;
import ru.pml.core.json.ModDiscoverer;
import ru.pml.core.lifecycle.v1.SimpleEventBus;
import ru.pml.core.mixin.v1.MixinConfigRegistrar;
import ru.pml.core.mixin.v1.ReflectiveMixinService;
import ru.pml.loader.api.Capabilities;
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
 * scheduler bridge/service, EventBus wiring and command dispatch.</p>
 */
public final class FoliaPmlLoaderAdapter {

    private static volatile JavaPlugin plugin;

    private ModLoader modLoader;
    private PlatformContext context;
    private FoliaSchedulerBridge scheduler;
    private FoliaSchedulerService schedulerService;
    private CommandService commandService;
    private Object networkService; // BukkitNetworkService or FoliaNetworkService
    private PermissionService permissionService;
    private FileDataService dataService;
    private boolean isFolia;

    public static JavaPlugin plugin() {
        JavaPlugin p = plugin;
        if (p == null) throw new IllegalStateException("FoliaPmlLoaderAdapter is not initialized");
        return p;
    }

    public void onEnable(JavaPlugin plugin) throws Exception {
        FoliaPmlLoaderAdapter.plugin = plugin;
        Side side = Side.SERVER;
        Path dataDir = plugin.getDataFolder().toPath();
        Path configDir = dataDir.resolve("config");
        Files.createDirectories(configDir);

        // Определяем, Folia сервер или обычный Paper/Bukkit
        isFolia = detectFolia();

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
        permissionService.loadState();
        permissionService.register(PermissionNode.of("pml.command", PermissionDefault.TRUE, "Access to base PML commands"));
        permissionService.register(PermissionNode.of("pml.command.reload", PermissionDefault.OP, "Soft-reload loaded PML mods"));
        SimpleCommandService simpleCommandService = new SimpleCommandService();
        CommandService commandService = new PermissionRegisteringCommandService(simpleCommandService, permissionService);
        this.scheduler = scheduler;
        this.schedulerService = schedulerService;
        this.commandService = commandService;
        this.permissionService = permissionService;

        // Выбираем сервисы в зависимости от типа сервера
        ru.pml.api.gui.v1.MenuService menuService;
        ru.pml.api.inventory.v1.InventoryService inventoryService;
        ru.pml.api.entity.v1.EntityService entityService;
        NetworkService networkService;
        ServerService serverService;
        DisplayService displayService;

        if (isFolia) {
            menuService = new FoliaMenuService(plugin);
            inventoryService = new FoliaInventoryService(schedulerService);
            entityService = new FoliaEntityService();
            networkService = new FoliaNetworkService(plugin);
            serverService = new FoliaServerService();
            displayService = new FoliaDisplayService(plugin);
            log.info("[PML] Running on Folia - using Folia-specific services");
        } else {
            menuService = new BukkitMenuService(plugin);
            inventoryService = new BukkitInventoryService(schedulerService);
            entityService = new BukkitEntityService();
            networkService = new BukkitNetworkService(plugin);
            serverService = new FoliaServerService();
            displayService = new FoliaDisplayService(plugin);
            log.info("[PML] Running on Paper/Bukkit - using Bukkit-compatible services");
        }

        this.networkService = networkService;

        PlatformContext ctx = new ContextBuilder()
                .platform(isFolia ? "folia" : "paper")
                .mcVersion("26.1.2")
                .side(side)
                .capabilities(Capabilities.builder()
                        .registerItems(false)
                        .registerBlocks(false)
                        .registerEntities(false)
                        .registerRecipes(false)
                        .clientRendering(false)
                        .regionScheduler(isFolia)
                        .bytecodeTransform(mixinService.supported())
                        .build())
                .service(ConfigFactory.class, new FileConfigFactory(configDir, eventBus))
                .service(MixinService.class, mixinService)
                .service(EventBus.class, eventBus)
                .service(Scheduler.class, schedulerService)
                .service(CommandService.class, commandService)
                .service(ServerService.class, serverService)
                .service(ru.pml.api.world.v1.WorldService.class, new FoliaWorldService(schedulerService))
                .service(ru.pml.api.gui.v1.MenuService.class, menuService)
                .service(ru.pml.api.inventory.v1.InventoryService.class, inventoryService)
                .service(DisplayService.class, displayService)
                .service(NetworkService.class, networkService)
                .service(PermissionService.class, permissionService)
                .service(ru.pml.api.registry.v1.RegistryService.class, new FoliaRegistryService())
                .service(DataService.class, (this.dataService = new FileDataService(dataDir.resolve("data"))))
                .service(CapabilityService.class, new SimpleCapabilityService())
                .service(ru.pml.api.item.v1.ItemService.class, new FoliaItemService())
                .service(ru.pml.api.entity.v1.EntityService.class, entityService)
                .service(FoliaSchedulerBridge.class, scheduler)
                .nativeHandle(plugin)
                .build();
        this.context = ctx;
        simpleCommandService.setPlatformContext(ctx);

        log.info("[PML] Loader adapter bootstrap (platform=" + (isFolia ? "folia" : "paper") + ", mc=26.1.2, side=SERVER)");
        log.info("[PML] data dir: " + dataDir.toAbsolutePath());
        log.info("[PML] config dir: " + configDir.toAbsolutePath());

        // Optional: self-attach mixin agent (no -javaagent flag) when agent classes are on classpath.
        tryInitMixinAgent(log);
        registerBuiltinMixinConfigEarly(log);

        ModLoader loader = new ModLoader(ctx);
        this.modLoader = loader;

        registerBuiltinCommands(commandService, plugin);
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

        // Global tick event.
        final EventBus bus = eventBus;
        final PlatformContext tickCtx = ctx;
        schedulerService.runGlobalRepeating(1L, 1L, () -> bus.post(new ServerEvents.Tick(tickCtx, schedulerService.currentTick())));

        // Bridge Bukkit/Paper events to PML EventBus.
        plugin.getServer().getPluginManager().registerEvents(new FoliaPmlEventBridge(ctx), plugin);
        log.info("[PML] Registered Bukkit->PML event bridge");

        // Lifecycle server events (Started/Ready).
        bus.post(new ServerEvents.Started(ctx));
        bus.post(new ServerEvents.Ready(ctx));
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static void registerBuiltinMixinConfigEarly(Logger log) throws Exception {
        ClassLoader cl = FoliaPmlLoaderAdapter.class.getClassLoader();
        if (cl.getResource("pml-builtin.mixins.json") == null) return;
        Class<?> mixins = Class.forName("org.spongepowered.asm.mixin.Mixins");
        mixins.getMethod("addConfiguration", String.class).invoke(null, "pml-builtin.mixins.json");
        log.info("[PML] Registered builtin mixin config (early): pml-builtin.mixins.json");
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
        PmlAgentInvoker.init();
        log.info("[PML] Mixin agent initIfNeeded() invoked (no -javaagent path)");
    }

    private static final class PmlAgentInvoker {
        private static void init() {
            ru.pml.loader.agent.PmlAgent.initIfNeeded();
        }
    }


    public void onDisable() throws Exception {
        if (permissionService != null) permissionService.saveState();
        if (dataService != null) dataService.flush();
        if (networkService != null) {
            if (networkService instanceof FoliaNetworkService) {
                ((FoliaNetworkService) networkService).shutdown();
            } else if (networkService instanceof BukkitNetworkService) {
                ((BukkitNetworkService) networkService).shutdown();
            }
            this.networkService = null;
        }
        FoliaSchedulerBridge scheduler = this.scheduler;
        if (scheduler != null) {
            scheduler.cancelAsyncTasks();
            this.scheduler = null;
        }
        FoliaSchedulerService schedulerService = this.schedulerService;
        if (schedulerService != null) {
            schedulerService.shutdown();
            this.schedulerService = null;
        }
        ModLoader loader = this.modLoader;
        PlatformContext ctx = this.context;
        EventBus bus = (ctx != null) ? ctx.optionalService(EventBus.class).orElse(null) : null;
        if (bus != null && ctx != null) {
            bus.post(new ServerEvents.Stopping(ctx));
        }
        if (loader != null) {
            // ModLoader.shutdown() posts LifecycleEvents.Shutdown.
            loader.shutdown();
            Logger.get("PML").info("Loader adapter shutdown complete");
            this.modLoader = null;
        }
        if (bus != null && ctx != null) {
            bus.post(new ServerEvents.Stopped(ctx));
        }
        this.context = null;
        this.commandService = null;
    }

}