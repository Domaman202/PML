package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.plugin.java.JavaPlugin;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.mixin.v1.MixinService;
import ru.pml.core.config.v1.FileConfigFactory;
import ru.pml.core.json.ModDiscoverer;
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
 */
public final class FoliaPmlLoaderAdapter {

    private ModLoader modLoader;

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
                .nativeHandle(plugin)
                .build();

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
        } catch (Exception e) {
            log.error("[PML] Failed to discover/start mods", e);
            throw new RuntimeException("PML bootstrap failed", e);
        }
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
        ModLoader loader = this.modLoader;
        if (loader != null) {
            try {
                loader.shutdown();
                System.out.println("[PML] Folia loader adapter shutdown complete");
            } catch (Throwable t) {
                System.err.println("[PML] shutdown error: " + t);
            }
            this.modLoader = null;
        }
    }
}
