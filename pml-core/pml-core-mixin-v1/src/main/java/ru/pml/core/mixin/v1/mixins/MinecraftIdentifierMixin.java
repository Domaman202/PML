package ru.pml.core.mixin.v1.mixins;

import org.spongepowered.asm.mixin.Mixin;
import ru.pml.api.base.Identifier;

/**
 * Делает нативный Minecraft Identifier совместимым с PML Identifier.
 */
@Mixin(targets = "net.minecraft.resources.Identifier")
public abstract class MinecraftIdentifierMixin implements Identifier {
}
