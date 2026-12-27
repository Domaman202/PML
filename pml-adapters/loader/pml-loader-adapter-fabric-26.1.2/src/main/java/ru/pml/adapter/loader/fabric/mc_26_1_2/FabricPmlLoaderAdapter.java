package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.core.config.v1.FileConfigFactory;
import ru.pml.core.json.ModDiscoverer;
import ru.pml.loader.api.Capabilities;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.Side;
import ru.pml.loader.core.ContextBuilder;
import ru.pml.loader.core.ModLoader;

import java.nio.file.Path;
import java.util.List;

/**
 * Минимальный bootstrap PML на Fabric 26.1.2.
 */
public final class FabricPmlLoaderAdapter {

    /**
     * Инициализирует PML на Fabric.
     */
    public void onInitialize() {
        Side side = FabricLoader.getInstance().getEnvironmentType() == net.fabricmc.api.EnvType.CLIENT
                ? Side.CLIENT : Side.SERVER;
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve("pml");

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
                        .build())
                .service(ConfigFactory.class, new FileConfigFactory(configDir))
                .nativeHandle(FabricLoader.getInstance())
                .build();

        Logger log = Logger.of(ctx);
        log.info("[PML] Fabric loader adapter bootstrap (platform=fabric, mc=26.1.2, side=" + side + ")");

        ModLoader loader = new ModLoader(ctx);
        try {
            List<ModContainer> mods = new ModDiscoverer(side, log).discover(getClass().getClassLoader());
            loader.loadAll(mods);
            loader.start();
            log.info("[PML] Loaded mods: " + loader.lastResolution().ordered().size());
        } catch (Exception e) {
            log.error("[PML] Failed to discover/start mods", e);
            throw new RuntimeException("PML bootstrap failed", e);
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> safeShutdown(log), "pml-shutdown"));
    }

    private static void safeShutdown(@NotNull Logger log) {
        // Полный shutdown wiring будет добавлен вместе с платформенным lifecycle.
        log.info("[PML] Shutdown hook (noop for now)");
    }
}
