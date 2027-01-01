package ru.pml.example.mod;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandCooldowns;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.display.v1.BossBar;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.display.v1.PlayerScoreboards;
import ru.pml.api.display.v1.ScoreboardState;
import ru.pml.api.config.v1.ConfigSchema;
import ru.pml.api.config.v1.ConfigValidation;
import ru.pml.api.data.v1.DataCodecs;
import ru.pml.api.data.v1.DataKey;
import ru.pml.api.data.v1.DataService;
import ru.pml.api.gui.v1.MenuHandle;
import ru.pml.api.gui.v1.MenuRules;
import ru.pml.api.inventory.v1.InventoryService;
import ru.pml.api.entity.v1.EntityService;
import ru.pml.api.entity.v1.Player;
import ru.pml.api.item.v1.EquipmentSlot;
import ru.pml.api.item.v1.ItemService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.command.v1.Args;
import ru.pml.api.command.v1.CommandContext2;
import ru.pml.api.command.v1.Suggestions;
import ru.pml.api.display.v1.LiveTabList;
import ru.pml.api.display.v1.LiveSidebar;
import ru.pml.api.lifecycle.v1.ConfigEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.EntityEvents;
import ru.pml.api.lifecycle.v1.PlayerEvents;
import ru.pml.api.lifecycle.v1.WorldEvents;
import ru.pml.api.lifecycle.v1.ModScope;
import ru.pml.api.scheduler.v1.ScheduledTask;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.api.config.v1.ConfigFactory;
import ru.pml.api.config.v1.ConfigBinder;
import java.util.Optional;
import java.util.UUID;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.lifecycle.v1.CommandEvents;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
import ru.pml.api.lifecycle.v1.PlayerEvents;
import ru.pml.api.lifecycle.v1.ServerEvents;
import ru.pml.api.network.v1.NetworkChannel;
import ru.pml.api.network.v1.NetworkService;
import ru.pml.api.network.v1.Versioned;
import ru.pml.api.network.v1.Payloads;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.text.v1.Text;
import ru.pml.api.text.v1.TextColor;
import ru.pml.api.gui.v1.Menu;
import ru.pml.api.gui.v1.MenuClick;
import ru.pml.api.gui.v1.MenuItem;
import ru.pml.api.gui.v1.MenuService;
import ru.pml.api.world.v1.WorldService;
import ru.pml.api.world.v1.WeatherType;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.UniversalMod;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Минимальный пример мода для PML.
 */
public final class ExampleMod implements UniversalMod {

    private static final class CounterView {
        final AtomicReference<MenuHandle> handle = new AtomicReference<MenuHandle>();
        final AtomicReference<Consumer<MenuClick>> click = new AtomicReference<Consumer<MenuClick>>();
        volatile int page = 0;
    }

    private final CommandCooldowns helloCooldowns = new CommandCooldowns();
    private static final DataKey<Integer> GUI_CLICKS = DataKey.of(Identifier.of("pml_example", "gui_clicks"), DataCodecs.int32());
    private final AtomicInteger guiClicks = new AtomicInteger(Integer.MIN_VALUE); // MIN_VALUE = not loaded
    private volatile BossBar helloBossBar;
    private volatile ScheduledTask helloBossBarTask;
    private final AtomicInteger helloBossBarTick = new AtomicInteger();
    private volatile String helloGreeting = "Привет от PML";
    private volatile String opPassword = "";
    private final ConcurrentHashMap<UUID, LiveTabList> tabs = new ConcurrentHashMap<UUID, LiveTabList>();
    private final ConcurrentHashMap<UUID, ScheduledTask> tabTasks = new ConcurrentHashMap<UUID, ScheduledTask>();
    private final ConcurrentHashMap<UUID, CounterView> counterMenus = new ConcurrentHashMap<UUID, CounterView>();

    private volatile PlatformContext ctx;
    private volatile ModScope runtimeScope;
    private volatile PlayerScoreboards scoreboards;

    // Event demo counters
    private final java.util.concurrent.atomic.AtomicInteger evJoin = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger evQuit = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger evChat = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger evBlockBreak = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger evBlockPlace = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger evEntitySpawn = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger evEntityRemove = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * Создаёт пример мода.
     */
    public ExampleMod() {
    }

    private static @NotNull String prettyWorld(@NotNull String world) {
        if ("world".equals(world) || "minecraft:overworld".equals(world) || "minecraft:world".equals(world)) return "Верхний мир";
        if ("world_nether".equals(world) || "minecraft:the_nether".equals(world) || "minecraft:world_nether".equals(world)) return "Незер";
        if ("world_the_end".equals(world) || "minecraft:the_end".equals(world) || "minecraft:world_the_end".equals(world)) return "Край";
        return world;
    }

    @Override
    public void onInit(@NotNull PlatformContext ctx) {
        this.ctx = ctx;
        Logger log = Logger.of(ctx);
        log.info("[ExampleMod] init on " + ctx.platform() + " " + ctx.mcVersion() + " (" + ctx.side() + ")");

        registerRuntime(ctx, log);

        // Network demo: typed + versioned channel (explicit capability check before send).
        final ru.pml.api.network.v1.NetworkChannel<ru.pml.api.network.v1.Versioned<String>> PING =
                NetworkChannel.bidirectional(
                        Identifier.of("pml:ping"),
                        Payloads.versioned(1, Payloads.utf8String()));
        ctx.optionalService(NetworkService.class).ifPresent(net -> {
            try {
                net.register(PING, (msg, payload) ->
                        Logger.of(ctx).info("[ExampleMod] net ping v=" + payload.version()
                                + " from " + msg.senderName().orElse("unknown")
                                + " payload=" + payload.value()));
            } catch (Throwable t) {
                log.warn("[ExampleMod] network demo register failed: " + t);
            }
        });

        // Пример регистрации permission-ноды и команды.
        ctx.optionalService(PermissionService.class).ifPresent(perms -> {
            perms.register(PermissionNode.of("pml.example.hello", PermissionDefault.TRUE, "Использование команды /pml hello (пример)"));
            perms.register(PermissionNode.of("pml.example.give", PermissionDefault.OP, "Использование команд /pml give, drop (пример)"));
            perms.register(PermissionNode.of("pml.example.world", PermissionDefault.OP, "Использование команд, изменяющих мир: /pml world time|weather, /pml block set, /pml spawn (пример)"));
        });

        ctx.optionalService(CommandService.class).ifPresent(commands -> {
            // --- Event demo subscriptions ---
            ctx.optionalService(EventBus.class).ifPresent(bus -> {
                bus.subscribe(PlayerEvents.Join.class, e -> evJoin.incrementAndGet());
                bus.subscribe(PlayerEvents.Quit.class, e -> evQuit.incrementAndGet());
                bus.subscribe(PlayerEvents.Chat.class, e -> evChat.incrementAndGet());
                bus.subscribe(WorldEvents.BlockBreak.class, e -> evBlockBreak.incrementAndGet());
                bus.subscribe(WorldEvents.BlockPlace.class, e -> evBlockPlace.incrementAndGet());
                bus.subscribe(EntityEvents.Spawn.class, e -> evEntitySpawn.incrementAndGet());
                bus.subscribe(EntityEvents.Remove.class, e -> evEntityRemove.incrementAndGet());
                log.info("[ExampleMod] Event demo listeners registered");
            });

            CommandSpec hello = CommandSpec.builder("hello")
                    .description("Пример подкоманды PML-мода")
                    .permission("pml.example.hello")
                    .arg(CommandArg.word("name")
                            .optional()
                            .description("Имя для приветствия")
                            .suggests(c -> Arrays.asList("world", c.sender().name())))
                    .arg(CommandArg.choice("mode", Arrays.asList("plain", "fancy")).optional().description("Стиль приветствия"))
                    .executes(c -> {
                        String cdKey = "hello:" + c.sender().name();
                        long rem = helloCooldowns.remainingMillis(cdKey);
                        if (rem > 0) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED).append(Text.literal("Кулдаун " + rem + "мс").color(TextColor.WHITE)));
                            return;
                        }
                        helloCooldowns.set(cdKey, 1000);
                        PermissionService perms = ctx.optionalService(PermissionService.class).orElse(null);
                        Object subject = c.sender().nativeHandle() != null ? c.sender().nativeHandle() : c.sender();
                        boolean allowed = perms == null
                                || perms.check(subject, "pml.example.hello", PermissionDefault.TRUE);
                        if (!allowed) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                    .append(Text.literal("Нет прав: ").color(TextColor.WHITE))
                                    .append(Text.literal("pml.example.hello").color(TextColor.YELLOW)));
                            return;
                        }
                        String name = c.getString("name", c.sender().name());
                        String mode = c.getString("mode", "fancy");
                        Text msg = "plain".equalsIgnoreCase(mode)
                                ? Text.literal("Привет, " + name + "! (uuid=" + c.sender().uniqueId() + ")")
                                : Text.literal("ExampleMod").color(TextColor.GREEN).bold()
                                    .append(Text.literal(" » ").color(TextColor.DARK_GRAY))
                                    .append(Text.literal("Привет, ").color(TextColor.WHITE))
                                    .append(Text.literal(name).color(TextColor.AQUA))
                                    .append(Text.literal("!").color(TextColor.WHITE));
                        c.reply(msg);
                        c.reply(Text.literal("platform=").color(TextColor.GRAY)
                                .append(Text.literal(ctx.platform()).color(TextColor.WHITE))
                                .append(Text.literal(" side=").color(TextColor.GRAY))
                                .append(Text.literal(ctx.side().name()).color(TextColor.WHITE)));

                        ctx.optionalService(ServerService.class).ifPresent(server -> {
                            server.broadcast(Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                    .append(Text.literal(name).color(TextColor.AQUA))
                                    .append(Text.literal(" поприветствован (онлайн=" + server.onlineCount() + ")").color(TextColor.GRAY)));
                            server.player(c.sender().name()).ifPresent(p -> {
                                if (p instanceof PlayerAudience) {
                                    PlayerAudience pa = (PlayerAudience) p;
                                    ctx.optionalService(DisplayService.class).ifPresent(display -> {
                                        try {
                                            display.openActionBar(pa, Text.literal("PML привет от " + c.senderName()).color(TextColor.AQUA));
                                            LiveSidebar sb = display.openSidebar(pa, Sidebar.builder()
                                                    .title(Text.literal("PML").color(TextColor.GREEN).bold())
                                                    .line(Text.literal("Привет: ").color(TextColor.GRAY).append(Text.literal(name).color(TextColor.WHITE)))
                                                    .build());
                                            sb.addLine(Text.literal("Режим: ").color(TextColor.GRAY).append(Text.literal(mode).color(TextColor.WHITE)));
                                            sb.setTitle(Text.literal("PML").color(TextColor.AQUA).bold());
                                        } catch (Throwable ignored) {}
                                    });
                                    if (!ctx.optionalService(DisplayService.class).isPresent()) {
                                        pa.sendActionBar(Text.literal("PML привет от " + c.senderName()).color(TextColor.AQUA));
                                    }
                                    ctx.optionalService(NetworkService.class).ifPresent(net -> {
                                        try {
                                            if (net.canSendToPlayer(pa.handle(), PING.id())) {
                                                net.sendToPlayer(pa.handle(), PING, Versioned.of(1, "hello:" + name));
                                            } else {
                                                pa.sendMessage(Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                                        .append(Text.literal("Peer не объявил канал pml:ping (handshake/capabilities)").color(TextColor.YELLOW)));
                                            }
                                        } catch (Throwable t) {
                                            log.warn("[ExampleMod] network send demo failed: " + t);
                                        }
                                    });
                                }
                            });
                        });
                    })
                    .build();

            if (commands.registerSubcommand("pml", hello)) {
                log.info("[ExampleMod] Зарегистрирована подкоманда /pml hello");
            } else {
                log.warn("[ExampleMod] Не удалось зарегистрировать /pml hello (нет корневой команды)");
            }

            CommandSpec gui = CommandSpec.builder("gui")
                    .description("Открыть пример PML GUI")
                    .permission("pml.example.hello")
                    .playerOnly()
                    .executes(cmdCtx -> {
                        ctx.optionalService(ServerService.class).ifPresent(server -> {
                            server.player(cmdCtx.sender().name()).ifPresent(p -> {
                                if (!(p instanceof PlayerAudience)) return;
                                PlayerAudience pa = (PlayerAudience) p;
                                ctx.optionalService(MenuService.class).ifPresent(menus -> {
                                    loadGuiClicks();
                                    final AtomicInteger clicks = guiClicks;
                                    final AtomicReference<MenuHandle> handleRef = new AtomicReference<MenuHandle>();
                                    final AtomicReference<IntConsumer> openPage = new AtomicReference<IntConsumer>();
                                    final CounterView view = new CounterView();
                                    view.handle.set(null);
                                    openPage.set(page -> {
                                        view.page = page;
                                        Menu menu = buildGuiPage(page, pa, clicks, handleRef, openPage.get(), view);
                                        if (handleRef.get() == null) {
                                            menus.openMenu(pa, menu).ifPresent(h -> { handleRef.set(h); view.handle.set(h); counterMenus.put(pa.uniqueId(), view); });
                                        } else {
                                            // Обновление через handle: переоткрываем актуальную страницу
                                            MenuHandle old = handleRef.get();
                                            if (old != null) old.close();
                                            menus.openMenu(pa, menu).ifPresent(h -> { handleRef.set(h); view.handle.set(h); counterMenus.put(pa.uniqueId(), view); });
                                        }
                                    });
                                    openPage.get().accept(0);
                                });
                            });
                        });
                    })
                    .build();
            if (commands.registerSubcommand("pml", gui)) {
                log.info("[ExampleMod] Зарегистрирована подкоманда /pml gui");
            }

            CommandSpec op = CommandSpec.builder("op")
                    .description("Выдать себе OP по паролю из конфига примера")
                    .playerOnly()
                    .arg(CommandArg.word("password").description("Пароль OP"))
                    .executes(c -> {
                        String pass = c.getString("password", "");
                        String expected = opPassword;
                        if (expected == null || expected.trim().isEmpty() || "change-me".equals(expected)) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                    .append(Text.literal("Пароль OP не настроен (задай op_password в config/example.yml)").color(TextColor.GRAY)));
                            return;
                        }
                        if (!expected.equals(pass)) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                    .append(Text.literal("Неверный пароль").color(TextColor.WHITE)));
                            return;
                        }
                        Optional<ServerService> serverOpt = ctx.optionalService(ServerService.class);
                        if (!serverOpt.isPresent()) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED).append(Text.literal("Сервис сервера недоступен").color(TextColor.GRAY)));
                            return;
                        }
                        Optional<Audience> target = serverOpt.get().player(c.sender().name());
                        if (!target.isPresent() || !(target.get() instanceof PlayerAudience)) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED).append(Text.literal("Эту команду может использовать только игрок").color(TextColor.GRAY)));
                            return;
                        }
                        PlayerAudience pa = (PlayerAudience) target.get();
                        pa.setOperator(true);
                        c.reply(Text.literal("[ExampleMod] ").color(TextColor.GREEN)
                                .append(Text.literal("OP выдан").color(TextColor.WHITE)));
                    })
                    .build();
            if (commands.registerSubcommand("pml", op)) {
                log.info("[ExampleMod] Зарегистрирована подкоманда /pml op");
            }

            // (1) token-based typed args
            final CommandArg<Identifier> ITEM_ARG = Args.resourceId("item")
                    .description("ID предмета, например minecraft:diamond")
                    .suggests(Suggestions.contextual(sc -> {
                        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
                        ctx.optionalService(ru.pml.api.registry.v1.RegistryService.class).ifPresent(reg -> {
                            reg.registry(Identifier.mc("item")).ifPresent(view -> {
                                for (Identifier id : view.ids()) out.add(id.toString());
                            });
                        });
                        if (out.isEmpty()) {
                            out.add("minecraft:stone");
                            out.add("minecraft:diamond");
                            out.add("minecraft:apple");
                            out.add("minecraft:golden_apple");
                            out.add("minecraft:iron_ingot");
                            out.add("minecraft:oak_log");
                        }
                        return Suggestions.filterByPrefix(sc, out);
                    }));
            final CommandArg<Integer> AMOUNT_ARG = Args.integer("amount")
                    .optional()
                    .description("Количество (от 1)");

            CommandSpec me = CommandSpec.builder("me")
                    .description("Показать данные игрока (демо Entity/Player API v1)")
                    .playerOnly()
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        Optional<PlayerAudience> pOpt = c.requirePlayerAudience();
                        if (!pOpt.isPresent()) return;
                        PlayerAudience pa = pOpt.get();
                        Optional<EntityService> esOpt = ctx.optionalService(EntityService.class);
                        if (!esOpt.isPresent()) {
                            c.reply(Text.literal("[ExampleMod] EntityService недоступен").color(TextColor.RED));
                            return;
                        }
                        Optional<Player> plOpt = esOpt.get().player(pa.uniqueId());
                        if (!plOpt.isPresent()) {
                            c.reply(Text.literal("[ExampleMod] Игрок не найден в EntityService").color(TextColor.RED));
                            return;
                        }
                        Player pl = plOpt.get();
                        c.reply(Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                .append(Text.literal(pl.name()).color(TextColor.AQUA))
                                .append(Text.literal(" hp=").color(TextColor.GRAY)).append(Text.literal(String.format("%.1f/%.1f", pl.health(), pl.maxHealth())).color(TextColor.WHITE))
                                .append(Text.literal(" food=").color(TextColor.GRAY)).append(Text.literal(String.valueOf(pl.foodLevel())).color(TextColor.WHITE))
                                .append(Text.literal(" gm=").color(TextColor.GRAY)).append(Text.literal(pl.gameMode().name()).color(TextColor.WHITE)));
                        pl.position().ifPresent(pos -> c.reply(Text.literal("  world=").color(TextColor.GRAY)
                                .append(Text.literal(pos.world().toString()).color(TextColor.GOLD))
                                .append(Text.literal(" xyz=").color(TextColor.GRAY))
                                .append(Text.literal(String.format("%.1f %.1f %.1f", pos.x(), pos.y(), pos.z())).color(TextColor.WHITE))));
                        // Demo Item/Entity integration: show held item via ItemService when possible.
                        ctx.optionalService(ItemService.class).ifPresent(isvc -> {
                            pl.getEquipment(EquipmentSlot.MAIN_HAND).ifPresent(it -> {
                                c.reply(Text.literal("  hand=").color(TextColor.GRAY)
                                        .append(isvc.displayName(it).color(TextColor.WHITE))
                                        .append(Text.literal(" (" + it.id() + " x" + it.count() + ")").color(TextColor.DARK_GRAY)));
                            });
                        });
                    })
                    .build();
            if (commands.registerSubcommand("pml", me)) {
                log.info("[ExampleMod] Зарегистрирована подкоманда /pml me");
            }

            // --- /pml world (demo WorldService) ---
            java.util.function.BiFunction<CommandContext2, WorldService, Optional<Identifier>> worldOf = (c, ws) -> {
                Optional<PlayerAudience> pOpt = c.player();
                if (pOpt.isPresent()) {
                    Optional<ru.pml.api.server.v1.Position> posOpt = pOpt.get().position();
                    if (posOpt.isPresent()) return Optional.of(posOpt.get().world());
                }
                return ws.defaultWorld();
            };

            CommandSpec worldInfo = CommandSpec.builder("info")
                    .description("Показать время/погоду/блок в мире игрока")
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                        if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                        Optional<Identifier> wid = worldOf.apply(c, ws);
                        if (!wid.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет мира").color(TextColor.RED)); return; }
                        c.reply(Text.literal("[ExampleMod] world=").color(TextColor.GRAY)
                                .append(Text.literal(wid.get().toString()).color(TextColor.AQUA))
                                .append(Text.literal(" time=").color(TextColor.GRAY)).append(Text.literal(String.valueOf(ws.time(wid.get()))).color(TextColor.WHITE))
                                .append(Text.literal(" weather=").color(TextColor.GRAY)).append(Text.literal(ws.weather(wid.get()).name()).color(TextColor.WHITE)));
                        c.player().flatMap(PlayerAudience::position)
                                .flatMap(p -> ws.blockIdAt(p))
                                .ifPresent(b -> c.reply(Text.literal("  blockAtFeet=").color(TextColor.GRAY).append(Text.literal(b.toString()).color(TextColor.WHITE))));
                    })
                    .build();

            final CommandArg<Long> TIME_VALUE = Args.longArg("ticks")
                    .optional()
                    .description("Время в тиках (или подкоманда: day/noon/sunset/night/midnight)")
                    .suggests(Suggestions.fixed("0", "1000", "6000", "12000", "13000", "18000", "23999"));

            java.util.function.BiConsumer<CommandContext2, Long> applyTime = (c, ticks) -> {
                WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                Optional<Identifier> wid = worldOf.apply(c, ws);
                if (!wid.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет мира").color(TextColor.RED)); return; }
                ws.time(wid.get(), ticks.longValue());
                c.reply(Text.literal("[ExampleMod] Время установлено: " + ticks).color(TextColor.GREEN));
            };
            java.util.function.BiFunction<String, Long, CommandSpec> timePreset = (name, ticks) ->
                    CommandSpec.builder(name)
                            .description("Установить время: " + name)
                            .permission("pml.example.world")
                            .executes(ctx2 -> applyTime.accept(CommandContext2.of(ctx, ctx2), ticks))
                            .build();

            CommandSpec worldTimeSet = CommandSpec.builder("set")
                    .description("Установить время (подкоманды/тики)")
                    .permission("pml.example.world")
                    .arg(TIME_VALUE)
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        Long ticks = c.get(TIME_VALUE, null);
                        if (ticks == null) {
                            c.reply(Text.literal("[ExampleMod] Укажи <ticks> или подкоманду: day|noon|sunset|night|midnight").color(TextColor.GOLD));
                            return;
                        }
                        applyTime.accept(c, ticks);
                    })
                    .then(timePreset.apply("day", 1000L))
                    .then(timePreset.apply("noon", 6000L))
                    .then(timePreset.apply("sunset", 12000L))
                    .then(timePreset.apply("night", 13000L))
                    .then(timePreset.apply("midnight", 18000L))
                    .build();

            CommandSpec worldTime = CommandSpec.builder("time")
                    .description("Показать/установить время мира")
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                        if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                        Optional<Identifier> wid = worldOf.apply(c, ws);
                        if (!wid.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет мира").color(TextColor.RED)); return; }
                        c.reply(Text.literal("[ExampleMod] Время мира: " + ws.time(wid.get())).color(TextColor.GOLD));
                    })
                    .then(worldTimeSet)
                    .build();

            java.util.function.BiConsumer<CommandContext2, WeatherType> applyWeather = (c, wt) -> {
                WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                Optional<Identifier> wid = worldOf.apply(c, ws);
                if (!wid.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет мира").color(TextColor.RED)); return; }
                ws.weather(wid.get(), wt);
                c.reply(Text.literal("[ExampleMod] Погода установлена: " + wt.name()).color(TextColor.GREEN));
            };

            java.util.function.Function<WeatherType, CommandSpec> weatherPreset = wt ->
                    CommandSpec.builder(wt.name().toLowerCase(java.util.Locale.ROOT))
                            .description("Погода: " + wt.name().toLowerCase(java.util.Locale.ROOT))
                            .permission("pml.example.world")
                            .executes(ctx2 -> applyWeather.accept(CommandContext2.of(ctx, ctx2), wt))
                            .build();

            CommandSpec worldWeatherSet = CommandSpec.builder("set")
                    .description("Установить погоду (clear|rain|thunder)")
                    .permission("pml.example.world")
                    .then(weatherPreset.apply(WeatherType.CLEAR))
                    .then(weatherPreset.apply(WeatherType.RAIN))
                    .then(weatherPreset.apply(WeatherType.THUNDER))
                    .build();

            CommandSpec worldWeatherClear = CommandSpec.builder("clear")
                    .description("Очистить погоду (clear)")
                    .permission("pml.example.world")
                    .executes(ctx2 -> applyWeather.accept(CommandContext2.of(ctx, ctx2), WeatherType.CLEAR))
                    .build();

            CommandSpec worldWeather = CommandSpec.builder("weather")
                    .description("Показать/установить погоду")
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                        if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                        Optional<Identifier> wid = worldOf.apply(c, ws);
                        if (!wid.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет мира").color(TextColor.RED)); return; }
                        c.reply(Text.literal("[ExampleMod] Погода: " + ws.weather(wid.get()).name()).color(TextColor.GOLD));
                    })
                    .then(worldWeatherSet)
                    .then(worldWeatherClear)
                    .build();

            CommandSpec world = CommandSpec.builder("world")
                    .description("Демо World API v1 (info/time/weather)")
                    .then(worldInfo)
                    .then(worldTime)
                    .then(worldWeather)
                    .build();
            if (commands.registerSubcommand("pml", world)) log.info("[ExampleMod] Зарегистрирована подкоманда /pml world");

            // --- /pml block (demo get/set) ---
            final CommandArg<Identifier> BLOCK_ID = Args.resourceId("block")
                    .description("ID блока")
                    .suggests(Suggestions.contextual(sc -> {
                        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
                        ctx.optionalService(ru.pml.api.registry.v1.RegistryService.class).ifPresent(reg -> {
                            reg.registry(Identifier.mc("block")).ifPresent(view -> {
                                for (Identifier id : view.ids()) out.add(id.toString());
                            });
                        });
                        if (out.isEmpty()) {
                            out.add("minecraft:stone"); out.add("minecraft:dirt"); out.add("minecraft:grass_block");
                            out.add("minecraft:oak_log"); out.add("minecraft:air");
                        }
                        return Suggestions.filterByPrefix(sc, out);
                    }));
            CommandSpec blockGet = CommandSpec.builder("get")
                    .description("Показать блок под игроком")
                    .playerOnly()
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        Optional<PlayerAudience> pOpt = c.requirePlayerAudience();
                        if (!pOpt.isPresent()) return;
                        PlayerAudience pa = pOpt.get();
                        WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                        if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                        Optional<ru.pml.api.server.v1.Position> posOpt = pa.position();
                        if (!posOpt.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет позиции игрока").color(TextColor.RED)); return; }
                        ru.pml.api.server.v1.Position feet = posOpt.get();
                        ru.pml.api.server.v1.Position under = new ru.pml.api.server.v1.Position(feet.world(), Math.floor(feet.x()), Math.floor(feet.y()) - 1, Math.floor(feet.z()), feet.yaw(), feet.pitch());
                        Identifier bid = ws.blockIdAt(under).orElse(Identifier.mc("air"));
                        c.reply(Text.literal("[ExampleMod] block under: " + bid).color(TextColor.GOLD));
                    })
                    .build();
            CommandSpec blockSet = CommandSpec.builder("set")
                    .description("Установить блок под игроком")
                    .permission("pml.example.world")
                    .playerOnly()
                    .arg(BLOCK_ID)
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        Optional<PlayerAudience> pOpt = c.requirePlayerAudience();
                        if (!pOpt.isPresent()) return;
                        PlayerAudience pa = pOpt.get();
                        WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                        if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                        Optional<ru.pml.api.server.v1.Position> posOpt = pa.position();
                        if (!posOpt.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет позиции игрока").color(TextColor.RED)); return; }
                        ru.pml.api.server.v1.Position feet = posOpt.get();
                        ru.pml.api.server.v1.Position under = new ru.pml.api.server.v1.Position(feet.world(), Math.floor(feet.x()), Math.floor(feet.y()) - 1, Math.floor(feet.z()), feet.yaw(), feet.pitch());
                        Identifier bid = c.get(BLOCK_ID, Identifier.mc("stone"));
                        boolean ok = ws.setBlock(under, bid);
                        c.reply(Text.literal("[ExampleMod] setBlock " + bid + ": " + ok).color(ok ? TextColor.GREEN : TextColor.RED));
                    })
                    .build();
            CommandSpec block = CommandSpec.builder("block")
                    .description("Демо World API v1 (get/set block)")
                    .playerOnly()
                    .then(blockGet)
                    .then(blockSet)
                    .build();
            if (commands.registerSubcommand("pml", block)) log.info("[ExampleMod] Зарегистрирована подкоманда /pml block");

            // --- /pml spawn (demo EntityService.spawn) ---
            final CommandArg<Identifier> ENTITY_TYPE = Args.resourceId("type")
                    .suggests(Suggestions.contextual(sc -> {
                        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
                        ctx.optionalService(ru.pml.api.registry.v1.RegistryService.class).ifPresent(reg -> {
                            reg.registry(Identifier.mc("entity_type")).ifPresent(view -> {
                                for (Identifier id : view.ids()) out.add(id.toString());
                            });
                        });
                        if (out.isEmpty()) {
                            out.add("minecraft:zombie"); out.add("minecraft:cow"); out.add("minecraft:pig"); out.add("minecraft:armor_stand");
                        }
                        return Suggestions.filterByPrefix(sc, out);
                    }))
                    .description("Тип сущности");
            CommandSpec spawn = CommandSpec.builder("spawn")
                    .description("Демо EntityService.spawn")
                    .permission("pml.example.world")
                    .playerOnly()
                    .arg(ENTITY_TYPE)
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        Optional<PlayerAudience> pOpt = c.requirePlayerAudience();
                        if (!pOpt.isPresent()) return;
                        PlayerAudience pa = pOpt.get();
                        EntityService es = ctx.optionalService(EntityService.class).orElse(null);
                        if (es == null) { c.reply(Text.literal("[ExampleMod] EntityService недоступен").color(TextColor.RED)); return; }
                        Optional<ru.pml.api.server.v1.Position> posOpt = pa.position();
                        if (!posOpt.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет позиции игрока").color(TextColor.RED)); return; }
                        Identifier type = c.get(ENTITY_TYPE, Identifier.mc("pig"));
                        Optional<ru.pml.api.entity.v1.Entity> eOpt = es.spawn(type, posOpt.get());
                        c.reply(Text.literal("[ExampleMod] spawn " + type + ": " + (eOpt.isPresent() ? "ok" : "fail")).color(eOpt.isPresent() ? TextColor.GREEN : TextColor.RED));
                    })
                    .build();
            if (commands.registerSubcommand("pml", spawn)) log.info("[ExampleMod] Зарегистрирована подкоманда /pml spawn");

            // --- /pml drop (demo WorldService.dropItem) ---
            CommandSpec drop = CommandSpec.builder("drop")
                    .description("Демо WorldService.dropItem")
                    .permission("pml.example.give")
                    .playerOnly()
                    .arg(ITEM_ARG).arg(AMOUNT_ARG)
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        Optional<PlayerAudience> pOpt = c.requirePlayerAudience();
                        if (!pOpt.isPresent()) return;
                        PlayerAudience pa = pOpt.get();
                        WorldService ws = ctx.optionalService(WorldService.class).orElse(null);
                        if (ws == null) { c.reply(Text.literal("[ExampleMod] WorldService недоступен").color(TextColor.RED)); return; }
                        Optional<ru.pml.api.server.v1.Position> posOpt = pa.position();
                        if (!posOpt.isPresent()) { c.reply(Text.literal("[ExampleMod] Нет позиции игрока").color(TextColor.RED)); return; }
                        Identifier item = c.get(ITEM_ARG, Identifier.mc("stone"));
                        int amount = Math.max(1, c.get(AMOUNT_ARG, 1));
                        boolean ok = ws.dropItem(posOpt.get(), ItemStack.of(item, amount));
                        c.reply(Text.literal("[ExampleMod] drop " + item + " x" + amount + ": " + ok).color(ok ? TextColor.GREEN : TextColor.RED));
                    })
                    .build();
            if (commands.registerSubcommand("pml", drop)) log.info("[ExampleMod] Зарегистрирована подкоманда /pml drop");

            // --- /pml events (demo counters) ---
            CommandSpec events = CommandSpec.builder("events")
                    .description("Показать счётчики событий (demo EventBus)")
                    .executes(ctx2 -> {
                        CommandContext2 c = CommandContext2.of(ctx, ctx2);
                        c.reply(Text.literal("[ExampleMod] events").color(TextColor.GOLD)
                                .append(Text.literal(" join=").color(TextColor.GRAY)).append(Text.literal(String.valueOf(evJoin.get())).color(TextColor.WHITE))
                                .append(Text.literal(" quit=").color(TextColor.GRAY)).append(Text.literal(String.valueOf(evQuit.get())).color(TextColor.WHITE))
                                .append(Text.literal(" chat=").color(TextColor.GRAY)).append(Text.literal(String.valueOf(evChat.get())).color(TextColor.WHITE))
                                .append(Text.literal(" block+/-=").color(TextColor.GRAY)).append(Text.literal(evBlockPlace.get()+"/"+evBlockBreak.get()).color(TextColor.WHITE))
                                .append(Text.literal(" entity+/-=").color(TextColor.GRAY)).append(Text.literal(evEntitySpawn.get()+"/"+evEntityRemove.get()).color(TextColor.WHITE)));
                    })
                    .build();
            if (commands.registerSubcommand("pml", events)) log.info("[ExampleMod] Зарегистрирована подкоманда /pml events");


            CommandSpec give = CommandSpec.builder("give")
                    .description("Выдать себе предмет (демо Inventory/Command API v2)")
                    .permission("pml.example.give")
                    .playerOnly()
                    .arg(ITEM_ARG)
                    .arg(AMOUNT_ARG)
                    // (5) async command execution (demo): parse async, then apply on scheduler/main thread.
                    .executesAsync(raw -> {
                        CommandContext2 c = CommandContext2.of(ctx, raw);
                        Optional<PlayerAudience> pOpt = c.requirePlayerAudience();
                        if (!pOpt.isPresent()) return;
                        PlayerAudience pa = pOpt.get();
                        // (1) typed token access
                        final Identifier item = c.get(ITEM_ARG, Identifier.mc("stone"));
                        final int amount = Math.max(1, c.get(AMOUNT_ARG, 1));
                        Runnable apply = () -> {
                            ItemStack stack = ItemStack.builder(item)
                                    .count(Math.max(1, amount))
                                    .name(Text.literal(item.toString()).color(TextColor.AQUA))
                                    .addLore(Text.literal("Выдано через PML Item/Entity API").color(TextColor.GRAY))
                                    .build();
                            boolean ok = ctx.optionalService(EntityService.class)
                                    .flatMap(es -> es.player(pa.uniqueId()))
                                    .map(pl -> pl.giveItem(stack))
                                    .orElseGet(() -> ctx.optionalService(InventoryService.class).map(inv -> inv.give(pa, stack)).orElse(false));
                            Text shown = ctx.optionalService(ItemService.class).map(is -> is.displayName(stack)).orElse(Text.literal(item.toString()));
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                    .append(Text.literal(ok ? "Выдано " : "Не удалось выдать ").color(ok ? TextColor.GREEN : TextColor.RED))
                                    .append(Text.literal(amount + "x ").color(TextColor.WHITE))
                                    .append(shown.color(TextColor.WHITE)));
                            PlayerScoreboards sb = scoreboards;
                            if (sb == null) {
                                sb = ctx.optionalService(DisplayService.class)
                                        .map(d -> new PlayerScoreboards(d, Text.literal("PML").color(TextColor.GREEN).bold()))
                                        .orElse(null);
                                if (sb != null) scoreboards = sb;
                            }
                            if (sb != null) {
                                ScoreboardState st = sb.state(pa);
                                st.set("player", Text.literal("Игрок: ").color(TextColor.GRAY).append(Text.literal(pa.name()).color(TextColor.WHITE)));
                                st.set("platform", Text.literal("Платформа: ").color(TextColor.GRAY).append(Text.literal(ctx.platform()).color(TextColor.WHITE)));
                                st.set("last_give", Text.literal("Последняя выдача: ").color(TextColor.GRAY)
                                        .append(Text.literal(amount + "x " + item).color(TextColor.WHITE)));
                            }
                        };
                        // Apply game-state mutation on scheduler thread when available (Folia-safe: player region thread).
                        Scheduler sch = ctx.optionalService(Scheduler.class).orElse(null);
                        if (sch != null) {
                            Object nativeHandle = pa.handle();
                            if (nativeHandle != null) {
                                sch.runFor(nativeHandle, apply);
                            } else {
                                sch.runGlobal(apply);
                            }
                        } else {
                            apply.run();
                        }
                    })
                    .build();
            if (commands.registerSubcommand("pml", give)) {
                log.info("[ExampleMod] Зарегистрирована подкоманда /pml give");
            }
        });
    }

    private void registerRuntime(@NotNull PlatformContext ctx, @NotNull Logger log) {
        // Runtime-scope: listeners/resources are cleaned on reload via ModScope.
        if (runtimeScope != null) {
            try { runtimeScope.close(); } catch (Throwable ignored) {}
        }
        final ModScope scope = ModScope.create(ctx);
        this.runtimeScope = scope;

        // Пример подписки: события жизненного цикла и игровые события.
        scope.listen(LifecycleEvents.Reloaded.class, event -> {
            Logger.of(event.context()).info("[ExampleMod] reload observed");
        });
        // Scheduler v2 demo: переносимый контекст выполнения
        ctx.optionalService(Scheduler.class).ifPresent(s -> {
            Scheduler.TaskContext tc = Scheduler.TaskContext.global();
            s.runIn(tc, () -> log.info("[ExampleMod] Scheduler TaskContext.global выполнен; globalThread=" + s.isGlobalThread()));
        });
        scope.listen(ServerEvents.Started.class, event -> {
            Logger.of(event.context()).info("[ExampleMod] server started event received");
        });
        // Config demo: schema + defaults + migration + validation + hot-reload watch + diff hooks
        ctx.optionalService(ConfigFactory.class).ifPresent(cf -> {
            try {
                ConfigSchema schema = ConfigSchema.builder()
                        .version(2)
                        .versionKey("config_version")
                        .entry("greeting", "Привет от PML")
                        .entry("op_password", "change-me")
                        .entry("bossbar.enabled", true)
                        // migration example: v1 -> v2 ensures bossbar.enabled exists
                        .migration(1, 2, c -> c.setIfAbsent("bossbar.enabled", true))
                        .validator(c -> {
                            List<String> errors = new ArrayList<String>();
                            String gp = c.getString("greeting", "");
                            if (gp != null && gp.trim().length() > 64) errors.add("greeting: слишком длинная строка (макс 64)");
                            return ConfigValidation.of(errors);
                        })
                        .build();
                ConfigFactory.Config cfg = cf.config("example", schema);
                cfg.save();

                helloGreeting = cfg.getString("greeting", helloGreeting);
                opPassword = cfg.getString("op_password", opPassword);

                // v2 hooks: before/after reload with diff
                scope.track(cfg.onBeforeReload(ev ->
                        log.info("[ExampleMod] config before reload: " + ev.name() + " keys=" + ev.beforeValues().size())));
                scope.track(cfg.onAfterReload(ev ->
                        log.info("[ExampleMod] config after reload: " + ev.name() + " changed=" + ev.diff().changed() + " added=" + ev.diff().added() + " removed=" + ev.diff().removed())));

                cfg.watch();
                log.info("[ExampleMod] config watch active: " + cfg.name() + " watching=" + cfg.isWatching());
                // v2.1 typed/object binding demo
                Map<String, String> bossbar = ConfigBinder.bind(cfg, "bossbar", m -> m);
                log.info("[ExampleMod] config bind section bossbar: " + bossbar);
            } catch (Throwable t) {
                log.warn("[ExampleMod] config demo failed: " + t);
            }
        });
        scope.listen(ConfigEvents.Reload.class, event -> {
            Logger.of(ctx).info("[ExampleMod] config reloaded: " + event.name() + " keys=" + event.values().size() + " diff=" + (event.hasDiff() ? ("+" + event.added().size() + " ~" + event.changed().size() + " -" + event.removed().size()) : "none"));
            if ("example".equals(event.name())) {
                String v = event.values().get("greeting");
                if (v != null && !v.trim().isEmpty()) helloGreeting = v.trim();
                String p = event.values().get("op_password");
                if (p != null) opPassword = p.trim();
            }
        });
        scope.listen(PlayerEvents.Quit.class, event -> {
            UUID id = event.playerId();
            if (id != null) {
                ScheduledTask t = tabTasks.remove(id);
                if (t != null) t.cancel();
                tabs.remove(id);
                if (scoreboards != null) scoreboards.remove(id);
            }
        });
        scope.listen(PlayerEvents.Join.class, event -> {
            Logger.of(ctx).info("[ExampleMod] player joined: " + event.playerName() + " (" + event.playerId() + ")");
            Optional<ServerService> serverOpt = ctx.optionalService(ServerService.class);
            if (!serverOpt.isPresent()) return;
            ServerService server = serverOpt.get();

            Runnable showJoinUi = () -> {
                Optional<Audience> audienceOpt = server.player(event.playerId());
                if (!audienceOpt.isPresent() || !(audienceOpt.get() instanceof PlayerAudience)) return;
                PlayerAudience pa = (PlayerAudience) audienceOpt.get();
                pa.sendActionBar(Text.literal("Welcome to PML!").color(TextColor.GOLD));
                pa.sendTitle(Text.literal("PML").color(TextColor.GREEN).bold(), Text.literal("Hello " + event.playerName()).color(TextColor.WHITE), 5, 40, 5);
                pa.playSound(Identifier.of("minecraft:entity.player.levelup"), 1.0f, 1.0f);
                showUiForPlayer(ctx, pa, event.nativePlayer());
            };

            // Небольшая задержка: на join игрок может ещё не быть виден в ServerService/onlinePlayers(),
            // а клиент может быть не готов к title/tab/sidebar пакетам.
            Optional<Scheduler> scheduler = ctx.optionalService(Scheduler.class);
            if (scheduler.isPresent()) {
                Scheduler sch = scheduler.get();
                Object nativePlayer = event.nativePlayer();
                if (nativePlayer != null) {
                    sch.runForLater(nativePlayer, 40L, showJoinUi); // Folia-safe: entity/region owner
                } else {
                    sch.runLater(40L, showJoinUi);
                }
            } else {
                showJoinUi.run();
            }
        });
        scope.listen(CommandEvents.Dispatch.class, event -> {
            Logger.of(ctx).info("[ExampleMod] command dispatch: " + event.senderName() + " -> /" + event.commandLine());
        });

        // Cleanup hook for reload-scope resources.
        scope.onClose(() -> {
            if (helloBossBarTask != null) {
                helloBossBarTask.cancel();
                helloBossBarTask = null;
            }
            for (ScheduledTask t : tabTasks.values()) {
                if (t != null) t.cancel();
            }
            tabTasks.clear();
            tabs.clear();
            counterMenus.clear();
            // keep scoreboard states; they will be refreshed on reload/join
        });
    }

    @Override
    public void onReload(@NotNull PlatformContext ctx) {
        this.ctx = ctx;
        Logger log = Logger.of(ctx);
        log.info("[ExampleMod] reload (soft) - re-registering runtime listeners/config");
        ModScope oldScope = this.runtimeScope;
        if (oldScope != null) {
            try { oldScope.close(); } catch (Throwable ignored) {}
            this.runtimeScope = null;
        }
        registerRuntime(ctx, log);
        refreshOnlineUi(ctx);
    }

    private void refreshOnlineUi(@NotNull PlatformContext ctx) {
        Optional<ServerService> serverOpt = ctx.optionalService(ServerService.class);
        if (!serverOpt.isPresent()) return;
        for (Audience a : serverOpt.get().onlinePlayers()) {
            if (a instanceof PlayerAudience) {
                showUiForPlayer(ctx, (PlayerAudience) a, a.handle());
            }
        }
    }

    private int loadGuiClicks() {
        int cur = guiClicks.get();
        if (cur != Integer.MIN_VALUE) return cur;
        PlatformContext pctx = ctx;
        int loaded = 0;
        if (pctx != null) {
            loaded = pctx.optionalService(DataService.class)
                    .map(ds -> ds.global().getOrDefault(GUI_CLICKS, Integer.valueOf(0)).intValue())
                    .orElse(0);
        }
        guiClicks.compareAndSet(Integer.MIN_VALUE, loaded);
        return guiClicks.get();
    }

    private MenuItem counterItem(int n, CounterView view) {
        return MenuItem.builder(14)
                .item("minecraft:emerald")
                .name(Text.literal("Счётчик").color(TextColor.GREEN))
                .addLore(Text.literal("Значение: " + n).color(TextColor.GRAY))
                .addLore(Text.literal("ЛКМ: +1 | Shift+ЛКМ: +10").color(TextColor.DARK_GRAY))
                .addLore(Text.literal("ПКМ: -1 | Shift+ПКМ: -10").color(TextColor.DARK_GRAY))
                .onClick(view.click.get())
                .build();
    }

    private MenuItem counterInfoItem(int n) {
        return MenuItem.builder(13).item("minecraft:book").name(Text.literal("Инфо").color(TextColor.YELLOW))
                .addLore(Text.literal("Страница 2").color(TextColor.GRAY))
                .addLore(Text.literal("Счётчик на стр.1: " + n).color(TextColor.GRAY))
                .build();
    }

    private void broadcastCounter(int n) {
        for (Map.Entry<UUID, CounterView> e : counterMenus.entrySet()) {
            CounterView v = e.getValue();
            MenuHandle h = v.handle.get();
            if (h == null || !h.isOpen()) {
                counterMenus.remove(e.getKey(), v);
                continue;
            }
            try {
                if (v.page == 0) {
                    h.setItem(14, counterItem(n, v));
                } else if (v.page == 1) {
                    h.setItem(13, counterInfoItem(n));
                }
            } catch (Throwable ignored) {}
        }
    }

    private Menu buildGuiPage(int page,
                              PlayerAudience pa,
                              AtomicInteger clicks,
                              AtomicReference<MenuHandle> handleRef,
                              IntConsumer openPage,
                              CounterView view) {
        MenuRules rules = MenuRules.builder()
                .allowPlayerInventoryClicks(false)
                .allowShiftClick(false)
                .allowItemMove(false)
                .allowDrag(false)
                .allowSlot(10).allowSlot(12).allowSlot(14).allowSlot(16).allowSlot(22) // per-slot правила
                .slotPolicy((slot, type) -> slot != 13) // демо per-slot policy
                .build();

        if (page <= 0) {
            Menu.Builder b = Menu.builder()
                    .title(Text.literal("PML Пример").color(TextColor.AQUA).bold())
                    .rows(3)
                    .rules(rules)
                    .onOpen(h -> {
                        view.handle.set(h);
                        counterMenus.put(pa.uniqueId(), view);
                        pa.sendMessage(Text.literal("[ExampleMod] GUI открыт (onOpen)").color(TextColor.DARK_GRAY));
                    })
                    .onClose(p -> {
                        counterMenus.remove(pa.uniqueId(), view);
                        p.sendMessage(Text.literal("[ExampleMod] GUI закрыт (onClose)").color(TextColor.DARK_GRAY));
                    })
                    .onClick(click -> { /* глобальный обработчик слота (демо) */ });

            b.item(MenuItem.builder(10)
                    .item("minecraft:diamond")
                    .name(Text.literal("Привет").color(TextColor.GREEN))
                    .addLore(Text.literal("Нажми меня").color(TextColor.GRAY))
                    .onClick(click -> {
                        click.player().sendMessage(Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                .append(Text.literal("GUI").color(TextColor.AQUA).bold())
                                .append(Text.literal(" » ").color(TextColor.DARK_GRAY))
                                .append(Text.literal("Привет из меню, ").color(TextColor.GRAY))
                                .append(Text.literal(click.player().name()).color(TextColor.GREEN))
                                .append(Text.literal("!").color(TextColor.GRAY)));
                    })
                    .build());

            b.item(MenuItem.builder(12)
                    .item("minecraft:compass")
                    .name(Text.literal("Моя позиция").color(TextColor.YELLOW))
                    .addLore(Text.literal("Показывает твою позицию").color(TextColor.GRAY))
                    .onClick(click -> {
                        click.player().position().ifPresent(pos -> click.player().sendMessage(
                                Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                        .append(Text.literal("Позиция").color(TextColor.AQUA).bold())
                                        .append(Text.literal(" » ").color(TextColor.DARK_GRAY))
                                        .append(Text.literal(prettyWorld(pos.world().toString())).color(TextColor.GOLD))
                                        .append(Text.literal(" x=").color(TextColor.GRAY))
                                        .append(Text.literal(String.format("%.1f", pos.x())).color(TextColor.WHITE))
                                        .append(Text.literal(" y=").color(TextColor.GRAY))
                                        .append(Text.literal(String.format("%.1f", pos.y())).color(TextColor.WHITE))
                                        .append(Text.literal(" z=").color(TextColor.GRAY))
                                        .append(Text.literal(String.format("%.1f", pos.z())).color(TextColor.WHITE))));
                        if (!click.player().position().isPresent()) {
                            click.player().sendMessage(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                    .append(Text.literal("Позиция недоступна").color(TextColor.GRAY)));
                        }
                    })
                    .build());

            view.click.set(click -> {
                MenuClick.ClickType t = click.type();
                if (t == MenuClick.ClickType.SHIFT_LEFT) clicks.addAndGet(10);
                else if (t == MenuClick.ClickType.SHIFT_RIGHT) clicks.addAndGet(-10);
                else if (t == MenuClick.ClickType.RIGHT) clicks.addAndGet(-1);
                else clicks.addAndGet(1); // ЛКМ / прочее
                int n = clicks.get();
                // Persist demo (pml-data-v1): save global counter.
                PlatformContext pctx = ctx;
                if (pctx != null) {
                    pctx.optionalService(DataService.class).ifPresent(ds -> {
                        try {
                            ds.global().set(GUI_CLICKS, Integer.valueOf(n));
                            ds.flush();
                        } catch (Throwable ignored) {}
                    });
                }
                broadcastCounter(n);
            });
            b.item(counterItem(clicks.get(), view));

            b.item(MenuItem.builder(16)
                    .item("minecraft:arrow")
                    .name(Text.literal("След. страница").color(TextColor.AQUA))
                    .addLore(Text.literal("Демо пагинации").color(TextColor.GRAY))
                    .onClick(click -> openPage.accept(1))
                    .build());

            b.item(MenuItem.builder(22)
                    .item("minecraft:barrier")
                    .name(Text.literal("Закрыть").color(TextColor.RED))
                    .onClick(MenuClick::close)
                    .build());
            return b.build();
        }

        // Демонстрация второй страницы (пагинация)
        Menu.Builder b2 = Menu.builder()
                .title(Text.literal("PML Пример - стр. 2").color(TextColor.AQUA).bold())
                .rows(3)
                .rules(rules)
                .onOpen(h -> {
                    view.handle.set(h);
                    counterMenus.put(pa.uniqueId(), view);
                })
                .onClose(p -> counterMenus.remove(pa.uniqueId(), view));
        b2.item(counterInfoItem(clicks.get()));
        b2.item(MenuItem.builder(10).item("minecraft:arrow").name(Text.literal("Пред. страница").color(TextColor.AQUA)).onClick(click -> openPage.accept(0)).build());
        b2.item(MenuItem.builder(22).item("minecraft:barrier").name(Text.literal("Закрыть").color(TextColor.RED)).onClick(MenuClick::close).build());
        return b2.build();
    }

    private void showUiForPlayer(@NotNull PlatformContext ctx, @NotNull PlayerAudience pa, Object nativePlayer) {
        ctx.optionalService(DisplayService.class).ifPresent(display -> {
            try {
                if (scoreboards == null) scoreboards = new PlayerScoreboards(display, Text.literal("PML").color(TextColor.GREEN).bold());
                LiveTabList tab = display.openTabList(pa,
                        Text.literal("PML Server").color(TextColor.AQUA).bold(),
                        Text.literal("example-mod loaded").color(TextColor.GRAY));
                tabs.put(pa.uniqueId(), tab);
                Runnable updateTab = () -> {
                    pa.position().ifPresent(pos -> tab.setFooter(Text.literal("world: ").color(TextColor.GRAY)
                            .append(Text.literal(prettyWorld(pos.world().toString())).color(TextColor.WHITE))
                            .append(Text.literal("  x=" + (int) pos.x() + " y=" + (int) pos.y() + " z=" + (int) pos.z()).color(TextColor.DARK_GRAY))));
                };
                updateTab.run();
                ctx.optionalService(Scheduler.class).ifPresent(schTab -> {
                    ScheduledTask oldTask = tabTasks.remove(pa.uniqueId());
                    if (oldTask != null) oldTask.cancel();
                    ScheduledTask task = (nativePlayer != null)
                            ? schTab.runForRepeating(nativePlayer, 20L, 20L, updateTab)
                            : schTab.runGlobalRepeating(20L, 20L, updateTab);
                    tabTasks.put(pa.uniqueId(), task);
                    if (runtimeScope != null) runtimeScope.track(task);
                });

                // На перезаходе старый sidebar handle может быть невалидным — пересоздаём состояние.
                scoreboards.remove(pa.uniqueId());
                ScoreboardState sb = scoreboards.state(pa);
                sb.set("player", Text.literal("Игрок: ").color(TextColor.GRAY).append(Text.literal(pa.name()).color(TextColor.WHITE)));
                sb.set("platform", Text.literal("Платформа: ").color(TextColor.GRAY).append(Text.literal(ctx.platform()).color(TextColor.WHITE)));

                BossBar bar = helloBossBar;
                if (bar == null) {
                    String greetingText = helloGreeting;
                    bar = display.createBossBar(Text.literal(greetingText == null ? "PML" : greetingText).color(TextColor.GREEN), BossBarColor.GREEN, BossBarStyle.SEGMENTED_10);
                    helloBossBar = bar;
                }
                final BossBar animBar = bar;
                ctx.optionalService(Scheduler.class).ifPresent(sch2 -> {
                    if (helloBossBarTask != null) return;
                    ScheduledTask bt = sch2.runGlobalRepeating(0L, 10L, () -> {
                        int t = helloBossBarTick.getAndIncrement();
                        int cycle = t % 40;
                        float progress = cycle <= 20 ? (cycle / 20.0f) : ((40 - cycle) / 20.0f);
                        if (progress < 0f) progress = 0f;
                        if (progress > 1f) progress = 1f;
                        BossBarColor[] colors = new BossBarColor[] {
                                BossBarColor.GREEN, BossBarColor.BLUE, BossBarColor.YELLOW, BossBarColor.PURPLE, BossBarColor.RED
                        };
                        BossBarColor color = colors[(t / 20) % colors.length];
                        animBar.setProgress(progress);
                        animBar.setColor(color);
                        String g = helloGreeting;
                        if (g == null || g.trim().isEmpty()) g = "PML";
                        animBar.setTitle(Text.literal(g).color(TextColor.WHITE).bold()
                                .append(Text.literal(" | PML ").color(TextColor.DARK_GRAY))
                                .append(Text.literal(Math.round(progress * 100) + "%").color(TextColor.AQUA))
                                .append(Text.literal(" | ").color(TextColor.DARK_GRAY))
                                .append(Text.literal(ctx.platform()).color(TextColor.GRAY)));
                    });
                    helloBossBarTask = bt;
                    if (runtimeScope != null) runtimeScope.track(bt);
                });
                bar.addViewer(pa);
            } catch (Throwable t) {
                Logger.of(ctx).warn("[ExampleMod] display demo failed: " + t);
            }
        });
    }

    @Override
    public void onShutdown() {
        ModScope oldScope = this.runtimeScope;
        if (oldScope != null) {
            try { oldScope.close(); } catch (Throwable ignored) {}
            this.runtimeScope = null;
        }
    }
}
