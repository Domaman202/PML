package ru.pml.core.mixin.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.mixin.v1.MixinService;
import ru.pml.api.mixin.v1.MixinSpec;

/**
 * Служба Mixin по умолчанию, не поддерживающая его.
 */
public final class NoopMixinService implements MixinService {

    @Override
    public boolean supported() {
        return false;
    }

    @Override
    public @NotNull String mapClassName(@NotNull String universalName) {
        return universalName;
    }

    @Override
    public void register(@NotNull MixinSpec spec) {
        throw new UnsupportedOperationException("Mixin is not supported on this platform/runtime");
    }
}
