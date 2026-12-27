package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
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
        this.context = ctx;

        Logger log = Logger.of(ctx);
        log.info("[PML] Fabric loader adapter bootstrap (platform=fabric, mc=26.1.2, side=" + side + ")");

        ModLoader loader = new ModLoader(ctx);
        this.modLoader = loader;
        try {
            List<ModContainer> mods = new ModDiscoverer(side, log).discover(getClass().getClassLoader());
            loader.loadAll(mods);
            loader.start();
            log.info("[PML] Loaded mods: " + loader.lastResolution().ordered().size());
        } catch (Exception e) {
            log.error("[PML] Failed to discover/start mods", e);
            throw new RuntimeException("PML bootstrap failed", e);
        }

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> shutdown());
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "pml-shutdown"));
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
        if (ctx == null || loader == null) {
            return;
        }
        Logger log = Logger.of(ctx);
        try {
            // ModLoader сейчас не имеет публичного shutdown-метода в нашей базе; добавим позже.
            log.info("[PML] Shutdown requested (mods loaded=" + loader.lastResolution().ordered().size() + ")");
        } catch (Exception e) {
            log.error("[PML] Shutdown failed", e);
        }
    }
}
