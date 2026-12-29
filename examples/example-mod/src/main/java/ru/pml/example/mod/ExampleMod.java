package ru.pml.example.mod;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandCooldowns;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.display.v1.BossBar;
import ru.pml.api.display.v1.BossBarColor;
import ru.pml.api.display.v1.BossBarStyle;
import ru.pml.api.display.v1.DisplayService;
import ru.pml.api.display.v2.PlayerScoreboards;
import ru.pml.api.display.v2.ScoreboardState;
import ru.pml.api.inventory.v2.InventoryService;
import ru.pml.api.inventory.v2.ItemStack;
import ru.pml.api.command.v2.Args;
import ru.pml.api.command.v2.CommandContext2;
import ru.pml.api.display.v1.LiveTabList;
import ru.pml.api.lifecycle.v1.ConfigEvents;
import ru.pml.api.lifecycle.v1.EventBus;
import ru.pml.api.lifecycle.v1.ModScope;
import ru.pml.api.scheduler.v1.ScheduledTask;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.api.config.v1.ConfigFactory;
import java.util.Optional;
import java.util.UUID;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.lifecycle.v1.CommandEvents;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
import ru.pml.api.lifecycle.v1.PlayerEvents;
import ru.pml.api.lifecycle.v1.ServerEvents;
import ru.pml.api.network.v1.NetworkService;
import ru.pml.api.network.v1.Payloads;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.text.v1.Text;
import ru.pml.api.text.v1.TextColor;
import ru.pml.api.gui.v1.Menu;
import ru.pml.api.gui.v1.MenuItem;
import ru.pml.api.gui.v1.MenuService;
import ru.pml.api.world.v1.WorldService;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.UniversalMod;

/**
 * Минимальный пример мода для PML.
 */
public final class ExampleMod implements UniversalMod {

    private final CommandCooldowns helloCooldowns = new CommandCooldowns();
    private volatile BossBar helloBossBar;
    private volatile ScheduledTask helloBossBarTask;
    private final java.util.concurrent.atomic.AtomicInteger helloBossBarTick = new java.util.concurrent.atomic.AtomicInteger();
    private volatile String helloGreeting = "Hello from PML";
    private volatile String opPassword = "";
    private final java.util.concurrent.ConcurrentHashMap<UUID, LiveTabList> tabs = new java.util.concurrent.ConcurrentHashMap<UUID, LiveTabList>();
    private final java.util.concurrent.ConcurrentHashMap<UUID, ScheduledTask> tabTasks = new java.util.concurrent.ConcurrentHashMap<UUID, ScheduledTask>();

    private volatile PlatformContext ctx;
    private volatile ModScope runtimeScope;
    private volatile PlayerScoreboards scoreboards;

    /**
     * Создаёт пример мода.
     */
    public ExampleMod() {
    }

    private static @NotNull String prettyWorld(@NotNull String world) {
        if ("world".equals(world) || "minecraft:overworld".equals(world)) return "Overworld";
        if ("world_nether".equals(world) || "minecraft:the_nether".equals(world)) return "Nether";
        if ("world_the_end".equals(world) || "minecraft:the_end".equals(world)) return "The End";
        return world;
    }

    @Override
    public void onInit(@NotNull PlatformContext ctx) {
        this.ctx = ctx;
        Logger log = Logger.of(ctx);
        log.info("[ExampleMod] init on " + ctx.platform() + " " + ctx.mcVersion() + " (" + ctx.side() + ")");

        registerRuntime(ctx, log);

        // Network demo: typed channel (id + codec + direction).
        final ru.pml.api.network.v1.NetworkChannel<String> PING =
                ru.pml.api.network.v1.NetworkChannel.bidirectional("pml:ping", Payloads.utf8String());
        ctx.optionalService(NetworkService.class).ifPresent(net -> {
            try {
                net.register(PING, (msg, payload) ->
                        Logger.of(ctx).info("[ExampleMod] net ping from " + msg.senderName().orElse("unknown") + " payload=" + payload));
            } catch (Throwable t) {
                log.warn("[ExampleMod] network demo register failed: " + t);
            }
        });

        // Пример регистрации permission-ноды и команды.
        ctx.optionalService(PermissionService.class).ifPresent(perms -> {
            perms.register(PermissionNode.of("pml.example.hello", PermissionDefault.TRUE, "Use /pml hello example command"));
            perms.register(PermissionNode.of("pml.example.give", PermissionDefault.OP, "Use /pml give example command"));
        });

        ctx.optionalService(CommandService.class).ifPresent(commands -> {
            CommandSpec hello = CommandSpec.builder("hello")
                    .description("Example PML mod subcommand")
                    .permission("pml.example.hello")
                    .arg(CommandArg.word("name")
                            .optional()
                            .description("Name to greet")
                            .suggests(c -> java.util.Arrays.asList("world", c.sender().name())))
                    .arg(CommandArg.choice("mode", java.util.Arrays.asList("plain", "fancy")).optional().description("Greeting style"))
                    .executes(c -> {
                        String cdKey = "hello:" + c.sender().name();
                        long rem = helloCooldowns.remainingMillis(cdKey);
                        if (rem > 0) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED).append(Text.literal("Cooldown " + rem + "ms").color(TextColor.WHITE)));
                            return;
                        }
                        helloCooldowns.set(cdKey, 1000);
                        PermissionService perms = ctx.optionalService(PermissionService.class).orElse(null);
                        Object subject = c.sender().nativeHandle() != null ? c.sender().nativeHandle() : c.sender();
                        boolean allowed = perms == null
                                || perms.check(subject, "pml.example.hello", PermissionDefault.TRUE);
                        if (!allowed) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                    .append(Text.literal("No permission: ").color(TextColor.WHITE))
                                    .append(Text.literal("pml.example.hello").color(TextColor.YELLOW)));
                            return;
                        }
                        String name = c.getString("name", c.sender().name());
                        String mode = c.getString("mode", "fancy");
                        Text msg = "plain".equalsIgnoreCase(mode)
                                ? Text.literal("Hello, " + name + "! (uuid=" + c.sender().uniqueId() + ")")
                                : Text.literal("ExampleMod").color(TextColor.GREEN).bold()
                                    .append(Text.literal(" » ").color(TextColor.DARK_GRAY))
                                    .append(Text.literal("Hello, ").color(TextColor.WHITE))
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
                                    .append(Text.literal(" was greeted (online=" + server.onlineCount() + ")").color(TextColor.GRAY)));
                            server.player(c.sender().name()).ifPresent(p -> {
                                if (p instanceof PlayerAudience) {
                                    PlayerAudience pa = (PlayerAudience) p;
                                    ctx.optionalService(DisplayService.class).ifPresent(display -> {
                                        try {
                                            display.openActionBar(pa, Text.literal("PML hello from " + c.senderName()).color(TextColor.AQUA));
                                            ru.pml.api.display.v1.LiveSidebar sb = display.openSidebar(pa, Sidebar.builder()
                                                    .title(Text.literal("PML").color(TextColor.GREEN).bold())
                                                    .line(Text.literal("Hello: ").color(TextColor.GRAY).append(Text.literal(name).color(TextColor.WHITE)))
                                                    .build());
                                            sb.addLine(Text.literal("Mode: ").color(TextColor.GRAY).append(Text.literal(mode).color(TextColor.WHITE)));
                                            sb.setTitle(Text.literal("PML").color(TextColor.AQUA).bold());
                                        } catch (Throwable ignored) {}
                                    });
                                    if (!ctx.optionalService(DisplayService.class).isPresent()) {
                                        pa.sendActionBar(Text.literal("PML hello from " + c.senderName()).color(TextColor.AQUA));
                                    }
                                    ctx.optionalService(NetworkService.class).ifPresent(net -> {
                                        try {
                                            net.sendToPlayer(pa.handle(), PING, "hello:" + name);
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
                log.info("[ExampleMod] Registered /pml hello subcommand");
            } else {
                log.warn("[ExampleMod] Could not register /pml hello (root command missing)");
            }

            CommandSpec gui = CommandSpec.builder("gui")
                    .description("Open example PML GUI")
                    .permission("pml.example.hello")
                    .executes(c -> {
                        ctx.optionalService(WorldService.class).ifPresent(ws -> {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.AQUA)
                                    .append(Text.literal("worlds=" + ws.worlds()).color(TextColor.GRAY)));
                            ws.defaultWorld().ifPresent(dw -> ws.spawn(dw).ifPresent(spawn ->
                                    c.reply(Text.literal("[ExampleMod] ").color(TextColor.AQUA)
                                            .append(Text.literal("spawn=" + spawn).color(TextColor.GRAY)))));
                        });
                        ctx.optionalService(ServerService.class).ifPresent(server -> {
                            server.player(c.sender().name()).ifPresent(p -> {
                                if (!(p instanceof PlayerAudience)) return;
                                PlayerAudience pa = (PlayerAudience) p;
                                ctx.optionalService(MenuService.class).ifPresent(menus -> {
                                    Menu menu = Menu.builder()
                                            .title(Text.literal("PML Example").color(TextColor.AQUA).bold())
                                            .rows(3)
                                            .item(MenuItem.builder(11)
                                                    .item("minecraft:diamond")
                                                    .name(Text.literal("Hello").color(TextColor.GREEN))
                                                    .addLore(Text.literal("Click me").color(TextColor.GRAY))
                                                    .onClick(click -> {
                                                        click.player().sendMessage(Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                                                .append(Text.literal("GUI").color(TextColor.AQUA).bold())
                                                                .append(Text.literal(" » ").color(TextColor.DARK_GRAY))
                                                                .append(Text.literal("Hello from menu, ").color(TextColor.GRAY))
                                                                .append(Text.literal(click.player().name()).color(TextColor.GREEN))
                                                                .append(Text.literal("!").color(TextColor.GRAY)));
                                                        click.close();
                                                    })
                                                    .build())
                                            .item(MenuItem.builder(15)
                                                    .item("minecraft:compass")
                                                    .name(Text.literal("My position").color(TextColor.YELLOW))
                                                    .addLore(Text.literal("Shows your position").color(TextColor.GRAY))
                                                    .onClick(click -> {
                                                        click.player().position().ifPresent(pos -> click.player().sendMessage(
                                                                Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                                                        .append(Text.literal("Position").color(TextColor.AQUA).bold())
                                                                        .append(Text.literal(" » ").color(TextColor.DARK_GRAY))
                                                                        .append(Text.literal(prettyWorld(pos.world())).color(TextColor.GOLD))
                                                                        .append(Text.literal(" x=").color(TextColor.GRAY))
                                                                        .append(Text.literal(String.format("%.1f", pos.x())).color(TextColor.WHITE))
                                                                        .append(Text.literal(" y=").color(TextColor.GRAY))
                                                                        .append(Text.literal(String.format("%.1f", pos.y())).color(TextColor.WHITE))
                                                                        .append(Text.literal(" z=").color(TextColor.GRAY))
                                                                        .append(Text.literal(String.format("%.1f", pos.z())).color(TextColor.WHITE))));
                                                        if (!click.player().position().isPresent()) {
                                                            click.player().sendMessage(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                                                    .append(Text.literal("Position unavailable").color(TextColor.GRAY)));
                                                        }
                                                    })
                                                    .build())
                                            .build();
                                    boolean ok = menus.open(pa, menu);
                                    if (!ok) c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED).append(Text.literal("Failed to open GUI").color(TextColor.WHITE)));
                                });
                            });
                        });
                    })
                    .build();
            if (commands.registerSubcommand("pml", gui)) {
                log.info("[ExampleMod] Registered /pml gui subcommand");
            }

            CommandSpec op = CommandSpec.builder("op")
                    .description("Grant OP with password from example config")
                    .arg(CommandArg.word("password").description("OP password"))
                    .executes(c -> {
                        String pass = c.getString("password", "");
                        String expected = opPassword;
                        if (expected == null || expected.trim().isEmpty() || "change-me".equals(expected)) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                    .append(Text.literal("OP password is not configured (set op_password in config/example.yml)").color(TextColor.GRAY)));
                            return;
                        }
                        if (!expected.equals(pass)) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED)
                                    .append(Text.literal("Wrong password").color(TextColor.WHITE)));
                            return;
                        }
                        Optional<ServerService> serverOpt = ctx.optionalService(ServerService.class);
                        if (!serverOpt.isPresent()) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED).append(Text.literal("Server service unavailable").color(TextColor.GRAY)));
                            return;
                        }
                        Optional<ru.pml.api.server.v1.Audience> target = serverOpt.get().player(c.sender().name());
                        if (!target.isPresent() || !(target.get() instanceof PlayerAudience)) {
                            c.reply(Text.literal("[ExampleMod] ").color(TextColor.RED).append(Text.literal("Only a player can use this command").color(TextColor.GRAY)));
                            return;
                        }
                        PlayerAudience pa = (PlayerAudience) target.get();
                        pa.setOperator(true);
                        c.reply(Text.literal("[ExampleMod] ").color(TextColor.GREEN)
                                .append(Text.literal("OP granted").color(TextColor.WHITE)));
                    })
                    .build();
            if (commands.registerSubcommand("pml", op)) {
                log.info("[ExampleMod] Registered /pml op subcommand");
            }

            CommandSpec give = CommandSpec.builder("give")
                    .description("Give item to yourself (Inventory API v2 demo)")
                    .permission("pml.example.give")
                    .arg(Args.word("item").description("Item id, e.g. minecraft:diamond"))
                    .arg(Args.integer("amount").optional().description("Amount"))
                    .executes(raw -> {
                        CommandContext2 c = CommandContext2.of(ctx, raw);
                        Optional<PlayerAudience> pOpt = c.requirePlayerAudience();
                        if (!pOpt.isPresent()) return;
                        PlayerAudience pa = pOpt.get();
                        String item = c.getString("item", "minecraft:stone");
                        int amount = c.getInt("amount", 1);
                        boolean ok = ctx.optionalService(InventoryService.class)
                                .map(inv -> inv.give(pa, ItemStack.of(item, amount)))
                                .orElse(false);
                        c.reply(Text.literal("[ExampleMod] ").color(TextColor.DARK_GRAY)
                                .append(Text.literal(ok ? "Given " : "Failed to give ").color(ok ? TextColor.GREEN : TextColor.RED))
                                .append(Text.literal(amount + "x " + item).color(TextColor.WHITE)));
                        PlayerScoreboards sb = scoreboards;
                        if (sb != null) {
                            sb.state(pa).set("last_give", Text.literal("Last give: ").color(TextColor.GRAY)
                                    .append(Text.literal(amount + "x " + item).color(TextColor.WHITE)));
                        }
                    })
                    .build();
            if (commands.registerSubcommand("pml", give)) {
                log.info("[ExampleMod] Registered /pml give subcommand");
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
        scope.listen(ServerEvents.Started.class, event -> {
            Logger.of(event.context()).info("[ExampleMod] server started event received");
        });
        // Config demo: defaults + hot-reload watch
        ctx.optionalService(ConfigFactory.class).ifPresent(cf -> {
            try {
                ConfigFactory.Config cfg = cf.config("example");
                cfg.setIfAbsent("greeting", "Hello from PML");
                cfg.setIfAbsent("op_password", "change-me");
                cfg.save();
                helloGreeting = cfg.getString("greeting", helloGreeting);
                opPassword = cfg.getString("op_password", opPassword);
                try { cfg.watch(); } catch (Throwable ignored) {}
                log.info("[ExampleMod] config watch active: " + cfg.name() + " watching=" + cfg.isWatching());
            } catch (Throwable t) {
                log.warn("[ExampleMod] config demo failed: " + t);
            }
        });
        scope.listen(ConfigEvents.Reload.class, event -> {
            Logger.of(ctx).info("[ExampleMod] config reloaded: " + event.name() + " keys=" + event.values().size());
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
            }
        });
        scope.listen(PlayerEvents.Join.class, event -> {
            Logger.of(ctx).info("[ExampleMod] player joined: " + event.playerName() + " (" + event.playerId() + ")");
            Optional<ServerService> serverOpt = ctx.optionalService(ServerService.class);
            if (!serverOpt.isPresent()) return;
            ServerService server = serverOpt.get();

            Runnable showJoinUi = () -> {
                Optional<ru.pml.api.server.v1.Audience> audienceOpt = server.player(event.playerId());
                if (!audienceOpt.isPresent() || !(audienceOpt.get() instanceof PlayerAudience)) return;
                PlayerAudience pa = (PlayerAudience) audienceOpt.get();
                pa.sendActionBar(Text.literal("Welcome to PML!").color(TextColor.GOLD));
                pa.sendTitle(Text.literal("PML").color(TextColor.GREEN).bold(), Text.literal("Hello " + event.playerName()).color(TextColor.WHITE), 5, 40, 5);
                pa.playSound("minecraft:entity.player.levelup", 1.0f, 1.0f);
                showUiForPlayer(ctx, pa, event.nativePlayer());
            };

            // Небольшая задержка: на join игрок может ещё не быть виден в ServerService/onlinePlayers(),
            // а клиент может быть не готов к title/tab/sidebar пакетам.
            java.util.Optional<ru.pml.api.scheduler.v1.Scheduler> scheduler = ctx.optionalService(Scheduler.class);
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
        for (ru.pml.api.server.v1.Audience a : serverOpt.get().onlinePlayers()) {
            if (a instanceof PlayerAudience) {
                showUiForPlayer(ctx, (PlayerAudience) a, a.handle());
            }
        }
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
                            .append(Text.literal(prettyWorld(pos.world())).color(TextColor.WHITE))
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

                ScoreboardState sb = scoreboards.state(pa);
                sb.set("player", Text.literal("Player: ").color(TextColor.GRAY).append(Text.literal(pa.name()).color(TextColor.WHITE)));
                sb.set("platform", Text.literal("Platform: ").color(TextColor.GRAY).append(Text.literal(ctx.platform()).color(TextColor.WHITE)));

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
