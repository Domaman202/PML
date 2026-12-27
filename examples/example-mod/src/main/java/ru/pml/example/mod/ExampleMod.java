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
            perms.register(PermissionNode.of("pml.example.hello", PermissionDefault.TRUE, "Use /pmlhello example command"));
        });
        ctx.optionalService(CommandService.class).ifPresent(commands -> {
            commands.register(CommandSpec.builder("pmlhello")
                    .description("Example PML mod command")
                    .permission("pml.example.hello")
                    .executes(c -> {
                        PermissionService perms = ctx.optionalService(PermissionService.class).orElse(null);
                        Object subject = c.sender().nativeHandle() != null ? c.sender().nativeHandle() : c.sender();
                        boolean allowed = perms == null
                                || perms.check(subject, "pml.example.hello", PermissionDefault.TRUE);
                        if (!allowed) {
                            c.reply("[ExampleMod] No permission: pml.example.hello");
                            return;
                        }
                        c.reply("[ExampleMod] Hello, " + c.sender().name() + "!");
                        c.reply("[ExampleMod] platform=" + ctx.platform() + " side=" + ctx.side().name());
                    })
                    .build());
            log.info("[ExampleMod] Registered /pmlhello command");
        });
    }

    @Override
    public void onShutdown() {
        // no-op
    }
}
