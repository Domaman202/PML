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
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.PlatformContext;
import ru.pml.loader.api.UniversalMod;

/**
 * Минимальный пример мода для PML.
 */
public final class ExampleMod implements UniversalMod {

    private final CommandCooldowns helloCooldowns = new CommandCooldowns();
    private volatile BossBar helloBossBar;

    /**
     * Создаёт пример мода.
     */
    public ExampleMod() {
    }

    @Override
    public void onInit(@NotNull PlatformContext ctx) {
        Logger log = Logger.of(ctx);
        log.info("[ExampleMod] init on " + ctx.platform() + " " + ctx.mcVersion() + " (" + ctx.side() + ")");

        // Пример подписки: события жизненного цикла и игровые события.
        ru.pml.api.lifecycle.v1.EventBus bus = ctx.service(ru.pml.api.lifecycle.v1.EventBus.class);
        bus.listen(LifecycleEvents.Reloaded.class, event -> {
            Logger.of(event.context()).info("[ExampleMod] reload observed");
        });
        bus.listen(ServerEvents.Started.class, event -> {
            Logger.of(event.context()).info("[ExampleMod] server started event received");
        });
        bus.listen(PlayerEvents.Join.class, event -> {
            Logger.of(ctx).info("[ExampleMod] player joined: " + event.playerName() + " (" + event.playerId() + ")");
            java.util.Optional<ServerService> serverOpt = ctx.optionalService(ServerService.class);
            Logger.of(ctx).info("[ExampleMod] join debug: ServerService present=" + serverOpt.isPresent());
            if (!serverOpt.isPresent()) return;
            ServerService server = serverOpt.get();

            Runnable showJoinUi = () -> {
                java.util.Optional<ru.pml.api.server.v1.Audience> audienceOpt = server.player(event.playerId());
                Logger.of(ctx).info("[ExampleMod] join debug: player audience present=" + audienceOpt.isPresent());
                if (!audienceOpt.isPresent()) {
                    Logger.of(ctx).info("[ExampleMod] join debug: online players=" + server.onlinePlayers().size());
                    return;
                }
                ru.pml.api.server.v1.Audience p = audienceOpt.get();
                if (!(p instanceof PlayerAudience)) {
                    Logger.of(ctx).info("[ExampleMod] join debug: audience is not PlayerAudience: " + p.getClass().getName());
                    return;
                }
                PlayerAudience pa = (PlayerAudience) p;
                Logger.of(ctx).info("[ExampleMod] join debug: showJoinUi running for " + event.playerName());
                try {
                    pa.sendActionBar(Text.literal("Welcome to PML!").color(TextColor.GOLD));
                    Logger.of(ctx).info("[ExampleMod] join debug: actionbar sent");
                } catch (Throwable t) {
                    Logger.of(ctx).warn("[ExampleMod] join debug: actionbar failed: " + t);
                }
                try {
                    pa.sendTitle(Text.literal("PML").color(TextColor.GREEN).bold(), Text.literal("Hello " + event.playerName()).color(TextColor.WHITE), 5, 40, 5);
                    Logger.of(ctx).info("[ExampleMod] join debug: title sent");
                } catch (Throwable t) {
                    Logger.of(ctx).warn("[ExampleMod] join debug: title failed: " + t);
                }
                try {
                    pa.playSound("minecraft:entity.player.levelup", 1.0f, 1.0f);
                    Logger.of(ctx).info("[ExampleMod] join debug: sound sent");
                } catch (Throwable t) {
                    Logger.of(ctx).warn("[ExampleMod] join debug: sound failed: " + t);
                }
                java.util.Optional<DisplayService> displayOpt = ctx.optionalService(DisplayService.class);
                Logger.of(ctx).info("[ExampleMod] join debug: DisplayService present=" + displayOpt.isPresent());
                if (displayOpt.isPresent()) {
                    DisplayService display = displayOpt.get();
                    try {
                        display.setTabList(pa, Text.literal("PML Server").color(TextColor.AQUA).bold(), Text.literal("example-mod loaded").color(TextColor.GRAY));
                        Logger.of(ctx).info("[ExampleMod] join debug: tablist sent");
                        display.setSidebar(pa, Sidebar.builder()
                                .title(Text.literal("PML").color(TextColor.GREEN).bold())
                                .line(Text.literal("Player: ").color(TextColor.GRAY).append(Text.literal(event.playerName()).color(TextColor.WHITE)))
                                .line(Text.literal("Platform: ").color(TextColor.GRAY).append(Text.literal(ctx.platform()).color(TextColor.WHITE)))
                                .build());
                        Logger.of(ctx).info("[ExampleMod] join debug: sidebar sent");
                        BossBar bar = helloBossBar;
                        if (bar == null) {
                            bar = display.createBossBar(Text.literal("PML Ready").color(TextColor.GREEN), BossBarColor.GREEN, BossBarStyle.SEGMENTED_10);
                            helloBossBar = bar;
                        }
                        bar.setProgress(1.0f);
                        bar.addViewer(pa);
                        Logger.of(ctx).info("[ExampleMod] join debug: bossbar shown");
                    } catch (Throwable t) {
                        log.warn("[ExampleMod] display demo failed: " + t);
                        t.printStackTrace(System.out);
                    }
                }
            };

            // Небольшая задержка: на join игрок может ещё не быть виден в ServerService/onlinePlayers(),
            // а клиент может быть не готов к title/tab/sidebar пакетам.
            java.util.Optional<ru.pml.api.scheduler.v1.Scheduler> scheduler = ctx.optionalService(ru.pml.api.scheduler.v1.Scheduler.class);
            Logger.of(ctx).info("[ExampleMod] join debug: Scheduler present=" + scheduler.isPresent());
            if (scheduler.isPresent()) {
                scheduler.get().runLater(40L, showJoinUi);
                Logger.of(ctx).info("[ExampleMod] join debug: scheduled showJoinUi in 40 ticks");
            } else {
                Logger.of(ctx).info("[ExampleMod] join debug: running showJoinUi immediately (no scheduler)");
                showJoinUi.run();
            }
        });
        bus.listen(CommandEvents.Dispatch.class, event -> {
            Logger.of(ctx).info("[ExampleMod] command dispatch: " + event.senderName() + " -> /" + event.commandLine());
        });

        // Network demo: register channel handler.
        ctx.optionalService(NetworkService.class).ifPresent(net -> {
            try {
                net.register("pml:ping", msg -> Logger.of(ctx).info("[ExampleMod] net ping from " + msg.senderName().orElse("unknown")
                        + " payload=" + Payloads.utf8(msg.payload())));
            } catch (Throwable t) {
                log.warn("[ExampleMod] network demo register failed: " + t);
            }
        });

        // Пример регистрации permission-ноды и команды.
        ctx.optionalService(PermissionService.class).ifPresent(perms -> {
            perms.register(PermissionNode.of("pml.example.hello", PermissionDefault.TRUE, "Use /pml hello example command"));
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
                                    pa.sendActionBar(Text.literal("PML hello from " + c.senderName()).color(TextColor.AQUA));
                                    ctx.optionalService(DisplayService.class).ifPresent(display -> {
                                        try {
                                            display.setSidebar(pa, Sidebar.builder()
                                                    .title(Text.literal("PML").color(TextColor.GREEN).bold())
                                                    .line(Text.literal("Hello: ").color(TextColor.GRAY).append(Text.literal(name).color(TextColor.WHITE)))
                                                    .line(Text.literal("Mode: ").color(TextColor.GRAY).append(Text.literal(mode).color(TextColor.WHITE)))
                                                    .build());
                                        } catch (Throwable ignored) {}
                                    });
                                    ctx.optionalService(NetworkService.class).ifPresent(net -> {
                                        try {
                                            net.sendToPlayer(pa.handle(), "pml:ping", Payloads.utf8("hello:" + name));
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
        });
    }

    @Override
    public void onShutdown() {
        // no-op
    }
}
