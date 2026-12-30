package ru.pml.api.capability.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;

/**
 * Стандартные capability-ключи PML.
 */
public final class Capabilities {
    private Capabilities() {}

    /** Capability для item handler'а. */
    public static final @NotNull Capability<ItemHandler> ITEM_HANDLER =
            Capability.of(Identifier.of("pml", "item_handler"), ItemHandler.class);

    /** Capability для energy storage. */
    public static final @NotNull Capability<EnergyStorage> ENERGY =
            Capability.of(Identifier.of("pml", "energy"), EnergyStorage.class);

    /** Capability для fluid storage. */
    public static final @NotNull Capability<FluidStorage> FLUID =
            Capability.of(Identifier.of("pml", "fluid"), FluidStorage.class);
}
