package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.api.ClientModInitializer;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.PlatformContext;

/**
 * Клиентский entrypoint PML loader adapter для Fabric.
 */
public final class FabricPmlClientMod implements ClientModInitializer {

    /** Создаёт entrypoint. */
    public FabricPmlClientMod() {
    }

    @Override
    public void onInitializeClient() {
        FabricPmlLoaderAdapter adapter = FabricPmlLoaderAdapter.get();
        if (adapter == null) {
            ru.pml.loader.api.Logger.stdout().info("[PML] Fabric client entrypoint: adapter is not initialized yet");
            return;
        }
        PlatformContext ctx = adapter.context();
        if (ctx != null) {
            Logger.of(ctx).info("[PML] Fabric client entrypoint initialized");
        }
    }
}
