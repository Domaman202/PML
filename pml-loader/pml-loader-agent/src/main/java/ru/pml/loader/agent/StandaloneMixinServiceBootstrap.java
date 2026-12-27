package ru.pml.loader.agent;

import org.spongepowered.asm.service.IMixinServiceBootstrap;

/**
 * Standalone Mixin service bootstrap for plain JVM/Paper/Folia environments.
 */
public final class StandaloneMixinServiceBootstrap implements IMixinServiceBootstrap {

    @Override
    public String getName() {
        return "PML-Standalone";
    }

    @Override
    public String getServiceClassName() {
        return "ru.pml.loader.agent.StandaloneMixinService";
    }

    @Override
    public void bootstrap() {
        // no-op
    }
}
