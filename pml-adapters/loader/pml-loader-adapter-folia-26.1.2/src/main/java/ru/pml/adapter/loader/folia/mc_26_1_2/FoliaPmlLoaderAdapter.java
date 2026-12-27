package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
import ru.pml.api.lifecycle.v1.ServerEvents;
import ru.pml.api.mixin.v1.MixinService;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.core.config.v1.FileConfigFactory;
import ru.pml.core.json.ModDiscoverer;
import ru.pml.core.lifecycle.v1.SimpleEventBus;
import ru.pml.core.mixin.v1.MixinConfigRegistrar;
import ru.pml.core.mixin.v1.ReflectiveMixinService;
import ru.pml.loader.api.Capabilities;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.Side;
import ru.pml.loader.core.ContextBuilder;
import ru.pml.loader.core.ModLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Minimal PML loader adapter for Folia/Paper 26.1.2.
 *
 * <p>Provides basic PML bootstrap, mod discovery/load lifecycle, mixin
 * bootstrap hook and minimal Folia service/command bridges.</p>
 */
public final class FoliaPmlLoaderAdapter {

    private ModLoader modLoader;
    private PlatformContext context;
    private FoliaSchedulerBridge scheduler;
    private FoliaSchedulerService schedulerService;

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
                plugin.getLogger().severe(message);
                if (cause != null) {
                    cause.printStackTrace(System.err);
                }
            }
        };

        MixinService mixinService = new ReflectiveMixinService();
        FoliaSchedulerBridge scheduler = new FoliaSchedulerBridge(plugin);
        FoliaSchedulerService schedulerService = new FoliaSchedulerService(plugin);
        EventBus eventBus = new SimpleEventBus();
        this.scheduler = scheduler;
        this.schedulerService = schedulerService;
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
                .service(ConfigFactory.class, new FileConfigFactory(configDir))
                .service(MixinService.class, mixinService)
                .service(EventBus.class, eventBus)
                .service(Scheduler.class, schedulerService)
                .service(FoliaSchedulerBridge.class, scheduler)
                .nativeHandle(plugin)
                .build();
        this.context = ctx;

        log.info("[PML] Folia loader adapter bootstrap (platform=folia, mc=26.1.2, side=SERVER)");
        log.info("[PML] data dir: " + dataDir.toAbsolutePath());
        log.info("[PML] config dir: " + configDir.toAbsolutePath());

        // Optional: self-attach mixin agent (no -javaagent flag) when agent classes are on classpath.
        tryInitMixinAgent(log);

        ModLoader loader = new ModLoader(ctx);
        this.modLoader = loader;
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
        } catch (Exception e) {
            log.error("[PML] Failed to discover/start mods", e);
            throw new RuntimeException("PML bootstrap failed", e);
        }
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!"pml".equalsIgnoreCase(command.getName())) return false;
        String sub = args.length > 0 ? args[0].toLowerCase() : "list";
        if ("list".equals(sub)) {
            ModLoader loader = this.modLoader;
            if (loader == null) {
                sender.sendMessage("[PML] loader not initialized");
                return true;
            }
            sender.sendMessage("[PML] mods=" + loader.mods().size());
            for (ModContainer c : loader.mods()) {
                sender.sendMessage(" - " + c.metadata().id() + " v" + c.metadata().version());
            }
            return true;
        }
        if ("reload".equals(sub)) {
            ModLoader loader = this.modLoader;
            if (loader == null) {
                sender.sendMessage("[PML] loader not initialized");
                return true;
            }
            try {
                loader.softReload();
                sender.sendMessage("[PML] soft reload complete (" + loader.mods().size() + " mods)");
            } catch (Throwable t) {
                sender.sendMessage("[PML] reload failed: " + t);
            }
            return true;
        }
        sender.sendMessage("[PML] usage: /pml [list|reload]");
        return true;
    }

    private static void tryInitMixinAgent(Logger log) {
        try {
            ClassLoader cl = ClassLoader.getSystemClassLoader();
            Class<?> agent = Class.forName("ru.pml.loader.agent.PmlAgent", true, cl);
            agent.getMethod("initIfNeeded").invoke(null);
            log.info("[PML] Mixin agent initIfNeeded() invoked (no -javaagent path)");
        } catch (ClassNotFoundException e) {
            // agent not on classpath - ok
        } catch (Throwable t) {
            log.warn("[PML] Mixin agent initIfNeeded() failed: " + t);
        }
    }

    public void onDisable() {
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
        if (loader != null) {
            try {
                if (ctx != null) {
                    EventBus bus = ctx.optionalService(EventBus.class).orElse(null);
                    if (bus != null) {
                        try { bus.post(new ServerEvents.Stopping()); } catch (Throwable ignored) {}
                    }
                }
                // ModLoader.shutdown() posts LifecycleEvents.Shutdown.
                loader.shutdown();
                System.out.println("[PML] Folia loader adapter shutdown complete");
            } catch (Throwable t) {
                System.err.println("[PML] shutdown error: " + t);
            }
            this.modLoader = null;
        }
        this.context = null;
    }
}
