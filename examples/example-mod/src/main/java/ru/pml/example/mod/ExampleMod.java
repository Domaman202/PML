package ru.pml.example.mod;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.lifecycle.v1.LifecycleEvents;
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
    }

    @Override
    public void onShutdown() {
        // no-op
    }
}
