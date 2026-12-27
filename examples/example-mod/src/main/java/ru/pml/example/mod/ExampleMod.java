package ru.pml.example.mod;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionNode;
import ru.pml.api.permission.v1.PermissionService;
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

        // Пример подписки: событие жизненного цикла уже публикуется ModLoader'ом.
        ctx.service(ru.pml.api.lifecycle.v1.EventBus.class).listen(LifecycleEvents.Reloaded.class, event -> {
            Logger.of(event.context()).info("[ExampleMod] reload observed");
        });

        // Пример регистрации permission-ноды и команды.
        ctx.optionalService(PermissionService.class).ifPresent(perms -> {
            perms.register(PermissionNode.of("pml.example.hello", PermissionDefault.TRUE, "Use /pml hello example command"));
        });

        ctx.optionalService(CommandService.class).ifPresent(commands -> {
            CommandSpec hello = CommandSpec.builder("hello")
                    .description("Example PML mod subcommand")
                    .permission("pml.example.hello")
                    .executes(c -> {
                        PermissionService perms = ctx.optionalService(PermissionService.class).orElse(null);
                        Object subject = c.sender().nativeHandle() != null ? c.sender().nativeHandle() : c.sender();
                        boolean allowed = perms == null
                                || perms.check(subject, "pml.example.hello", PermissionDefault.TRUE);
                        if (!allowed) {
                            c.reply("§c[ExampleMod] §fNo permission: §epml.example.hello");
                            return;
                        }
                        c.reply("§a§lExampleMod §8» §fHello, §b" + c.sender().name() + "§f!");
                        c.reply("§7platform=§f" + ctx.platform() + " §7side=§f" + ctx.side().name());
                    })
                    .build();

            commands.get("pml").ifPresent(root -> {
                if (root.child("hello") != null) {
                    log.info("[ExampleMod] /pml hello already registered");
                    return;
                }
                CommandSpec.Builder b = CommandSpec.builder(root.name())
                        .description(root.description())
                        .permission(root.permission())
                        .hidden(root.hidden());
                for (String a : root.aliases()) b.aliases(a);
                for (CommandSpec ch : root.children()) b.then(ch);
                b.then(hello);
                if (root.handler() != null) b.executes(root.handler());
                // args (root currently has none, but preserve)
                try {
                    for (ru.pml.api.command.v1.CommandArg arg : root.args()) b.arg(arg);
                } catch (Throwable ignored) {}
                commands.register(b.build());
                log.info("[ExampleMod] Registered /pml hello subcommand");
            });
        });
    }

    @Override
    public void onShutdown() {
        // no-op
    }
}
