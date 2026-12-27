package ru.pml.example.mod;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.lifecycle.v1.CommandEvents;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
import ru.pml.api.lifecycle.v1.PlayerEvents;
import ru.pml.api.lifecycle.v1.ServerEvents;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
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
        });
        bus.listen(CommandEvents.Dispatch.class, event -> {
            Logger.of(ctx).info("[ExampleMod] command dispatch: " + event.senderName() + " -> /" + event.commandLine());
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
