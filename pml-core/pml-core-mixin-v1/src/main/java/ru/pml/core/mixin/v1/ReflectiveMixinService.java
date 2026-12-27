package ru.pml.core.mixin.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.mixin.v1.MixinService;
import ru.pml.api.mixin.v1.MixinSpec;

/**
 * MixinService, который регистрирует конфиги через SpongePowered Mixin reflection API.
 * Работает на платформах, где Mixin есть в runtime.
 */
public final class ReflectiveMixinService implements MixinService {

    private final boolean available;

    /**
     * Создаёт сервис и определяет доступность Mixin.
     */
    public ReflectiveMixinService() {
        this.available = detect();
    }

    private static boolean detect() {
        try {
            Class.forName("org.spongepowered.asm.mixin.Mixins");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public boolean supported() {
        return available;
    }

    @Override
    public @NotNull String mapClassName(@NotNull String universalName) {
        return universalName;
    }

    @Override
    public void register(@NotNull MixinSpec spec) {
        if (!available) {
            throw new UnsupportedOperationException("Mixin is not supported on this platform/runtime");
        }
        throw new UnsupportedOperationException("Direct MixinSpec registration is not implemented yet; use mixin configs in pml.mod.json");
    }
}
