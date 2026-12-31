package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.ClientCommandService;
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
import ru.pml.api.lifecycle.v1.WorldEvents;
import ru.pml.api.lifecycle.v1.EntityEvents;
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
import ru.pml.core.command.v1.SimpleClientCommandService;
import ru.pml.core.command.v1.SimpleCommandService;
import ru.pml.core.command.v1.PermissionRegisteringClientCommandService;
import ru.pml.core.command.v1.PermissionRegisteringCommandService;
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

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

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
    private volatile @Nullable PermissionService permissionService;
    private volatile @Nullable CommandService commandService;
    private volatile @Nullable ClientCommandService clientCommandService;
    private volatile @Nullable net.minecraft.server.MinecraftServer mcServer;
    private volatile @Nullable FabricNetworkService networkService;
    private volatile @Nullable ru.pml.core.data.v1.FileDataService dataService;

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
     * @return сервис команд (может быть {@code null} до инициализации)
     */
    public @Nullable CommandService commandService() {
        return commandService;
    }

    /**
     * @return сервис клиентских команд (может быть {@code null} до инициализации / на сервере)
     */
    public @Nullable ClientCommandService clientCommandService() {
        return clientCommandService;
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
        this.permissionService = permissionService;
        try { permissionService.loadState(); } catch (Throwable ignored) {}
        permissionService.register(PermissionNode.of("pml.command", PermissionDefault.TRUE, "Access to base PML commands"));
        permissionService.register(PermissionNode.of("pml.command.reload", PermissionDefault.OP, "Soft-reload loaded PML mods"));
        SimpleCommandService simpleCommandService = new SimpleCommandService();
        CommandService commandService = new PermissionRegisteringCommandService(simpleCommandService, permissionService);
        ClientCommandService clientCommandService = side.isClient()
                ? new PermissionRegisteringClientCommandService(new SimpleClientCommandService(), permissionService)
                : null;
        MixinService mixinService = new ReflectiveMixinService();
        this.schedulerService = schedulerService;
        this.commandService = commandService;
        this.clientCommandService = clientCommandService;

        ContextBuilder ctxBuilder = new ContextBuilder()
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
                .service(ConfigFactory.class, new FileConfigFactory(configDir, eventBus))
                .service(MixinService.class, mixinService)
                .service(EventBus.class, eventBus)
                .service(Scheduler.class, schedulerService)
                .service(CommandService.class, commandService)
                .service(ServerService.class, new FabricServerService(() -> this.mcServer))
                .service(ru.pml.api.world.v1.WorldService.class, new FabricWorldService(() -> this.mcServer, schedulerService))
                .service(ru.pml.api.gui.v1.MenuService.class, new FabricMenuService())
                .service(ru.pml.api.inventory.v1.InventoryService.class, new FabricInventoryService())
                .service(DisplayService.class, new FabricDisplayService())
                .service(NetworkService.class, (this.networkService = new FabricNetworkService(() -> this.mcServer)))
                .service(PermissionService.class, permissionService)
                .service(ru.pml.api.registry.v1.RegistryService.class, new FabricRegistryService())
                .service(ru.pml.api.data.v1.DataService.class, (this.dataService = new ru.pml.core.data.v1.FileDataService(configDir.resolve("data"))))
                .service(ru.pml.api.capability.v1.CapabilityService.class, new ru.pml.core.capability.v1.SimpleCapabilityService())
                .service(ru.pml.api.item.v1.ItemService.class, new FabricItemService())
                .service(ru.pml.api.entity.v1.EntityService.class, new FabricEntityService(() -> this.mcServer))
                .nativeHandle(FabricLoader.getInstance());
        if (clientCommandService != null) {
            ctxBuilder.service(ClientCommandService.class, clientCommandService);
        }
        PlatformContext ctx = ctxBuilder.build();
        this.context = ctx;
        simpleCommandService.setPlatformContext(ctx);

        Logger log = Logger.of(ctx);
        registerBuiltinMixinConfigEarly(log);
        log.info("[PML] Fabric loader adapter bootstrap (platform=fabric, mc=26.1.2, side=" + side + ")");

        ModLoader loader = new ModLoader(ctx);
        this.modLoader = loader;

        registerBuiltinCommands(commandService);
        if (side.isClient() && clientCommandService != null) {
            try {
                clientCommandService.register(PmlBuiltinCommands.clientRoot(ctx, loader));
            } catch (Throwable t) {
                log.warn("[PML] Failed to register client builtin commands: " + t);
            }
        }
        new FabricCommandBridge(commandService, permissionService, ctx).register();
        if (side.isClient() && clientCommandService != null) {
            try {
                new FabricClientCommandBridge(clientCommandService, permissionService, ctx).register();
                log.info("[PML] Fabric client command bridge registered (common init)");
            } catch (Throwable t) {
                log.warn("[PML] Failed to register client command bridge: " + t);
            }
        }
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
                UUID id = player.getUUID();
                String name = player.getName().getString();
                // Откладываем на следующий server task, чтобы игрок уже был в player list / сервисах.
                server.execute(() -> {
                    try {
                        eventBus.post(new PlayerEvents.Join(ctx, id, name, player));
                    } catch (Throwable t) {
                        log.error("[PML] Player join event dispatch failed", t);
                    }
                });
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

        // Player death/respawn (best-effort)
        try {
            ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
                try {
                    eventBus.post(new PlayerEvents.Respawn(ctx, newPlayer.getUUID(), newPlayer.getName().getString(), newPlayer));
                } catch (Throwable t) {
                    log.error("[PML] Player respawn event dispatch failed", t);
                }
            });
        } catch (Throwable ignored) {}

        // Block break (cancellable)
        try {
            PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
                try {
                    ru.pml.api.base.Identifier worldId = FabricIdentifiers.fromMinecraft(((net.minecraft.server.level.ServerLevel) world).dimension().identifier());
                    ru.pml.api.base.Identifier blockId;
                    try { blockId = FabricIdentifiers.fromMinecraft(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock())); }
                    catch (Throwable ex) { blockId = ru.pml.api.base.Identifier.mc("unknown"); }
                    WorldEvents.BlockBreak ev = new WorldEvents.BlockBreak(ctx, worldId, pos.getX(), pos.getY(), pos.getZ(), blockId, player.getUUID(), player);
                    eventBus.post(ev);
                    return !ev.isCancelled();
                } catch (Throwable t) {
                    log.error("[PML] Block break event dispatch failed", t);
                    return true;
                }
            });
        } catch (Throwable t) {
            log.warn("[PML] Failed to register block break hook: " + t);
        }

        // Entity load/unload (best-effort)
        try {
            ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
                try {
                    if (entity instanceof ServerPlayer) return;
                    ru.pml.api.base.Identifier worldId = FabricIdentifiers.fromMinecraft(world.dimension().identifier());
                    ru.pml.api.base.Identifier typeId;
                    try { typeId = FabricIdentifiers.fromMinecraft(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())); }
                    catch (Throwable ex) { typeId = ru.pml.api.base.Identifier.mc("unknown"); }
                    eventBus.post(new EntityEvents.Spawn(ctx, entity.getUUID(), typeId, worldId, entity));
                } catch (Throwable ignored) {}
            });
            ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
                try {
                    if (entity instanceof ServerPlayer) return;
                    ru.pml.api.base.Identifier worldId = FabricIdentifiers.fromMinecraft(world.dimension().identifier());
                    ru.pml.api.base.Identifier typeId;
                    try { typeId = FabricIdentifiers.fromMinecraft(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())); }
                    catch (Throwable ex) { typeId = ru.pml.api.base.Identifier.mc("unknown"); }
                    eventBus.post(new EntityEvents.Remove(ctx, entity.getUUID(), typeId, worldId, entity));
                } catch (Throwable ignored) {}
            });
        } catch (Throwable t) {
            log.warn("[PML] Failed to register entity lifecycle hooks: " + t);
        }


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
            org.spongepowered.asm.mixin.Mixins.addConfiguration("pml-builtin.mixins.json");
            log.info("[PML] Registered builtin mixin config (early): pml-builtin.mixins.json");
        } catch (Throwable t) {
            // mixin not present or too late - ignore
        }
    }
    private void registerBuiltinCommands(CommandService commands) {
        commands.register(PmlBuiltinCommands.root(this.context, this.modLoader, commands));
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
            try { if (permissionService != null) permissionService.saveState(); } catch (Throwable ignored) {}
            try { if (dataService != null) dataService.flush(); } catch (Throwable ignored) {}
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

}
