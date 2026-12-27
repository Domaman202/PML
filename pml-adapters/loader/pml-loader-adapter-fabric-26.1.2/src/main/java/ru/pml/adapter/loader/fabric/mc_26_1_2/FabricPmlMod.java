package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.fabricmc.api.ModInitializer;

/**
 * Fabric entrypoint для PML loader adapter.
 */
public final class FabricPmlMod implements ModInitializer {

    /** Создаёт entrypoint. */
    public FabricPmlMod() {
    }

    @Override
    public void onInitialize() {
        new FabricPmlLoaderAdapter().onInitialize();
    }
}
