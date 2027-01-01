package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.core.item.v1.AbstractItemService;
import ru.pml.loader.api.Logger;

import java.util.Optional;

/**
 * Fabric реализация {@link ru.pml.api.item.v1.ItemService}.
 */
final class FabricItemService extends AbstractItemService {

    @Override
    public boolean isEmpty(@Nullable Object nativeStack) {
        if (nativeStack == null) return true;
        if (nativeStack instanceof ItemStack) return ((ItemStack) nativeStack).isEmpty();
        return true;
    }

    @Override
    public boolean isAir(@NotNull Identifier itemId) {
        if (itemId == null) return true;
        try {
            net.minecraft.resources.Identifier id = FabricIdentifiers.toMinecraft(itemId);
            ItemStack probe = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            return probe.isEmpty() || super.isAir(itemId);
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to check air for item " + itemId, t);
            return super.isAir(itemId);
        }
    }

    @Override
    public int maxStackSize(@NotNull Identifier itemId) {
        try {
            net.minecraft.resources.Identifier id = FabricIdentifiers.toMinecraft(itemId);
            ItemStack probe = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            int m = probe.getMaxStackSize();
            return m > 0 ? m : 64;
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to get max stack size for item " + itemId, t);
            return 64;
        }
    }

    @Override
    public @NotNull Optional<ru.pml.api.inventory.v1.ItemStack> toPortable(@Nullable Object nativeStack) {
        if (!(nativeStack instanceof ItemStack)) return Optional.empty();
        ItemStack mc = (ItemStack) nativeStack;
        if (mc.isEmpty()) return Optional.empty();
        try {
            return Optional.of(FabricInventoryService.fromNative(mc));
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to convert item to portable", t);
            return Optional.empty();
        }
    }

    @Override
    public @NotNull Optional<Object> toNative(@Nullable ru.pml.api.inventory.v1.ItemStack stack) {
        if (stack == null || isEmpty(stack)) return Optional.empty();
        try {
            ItemStack mc = FabricInventoryService.toNative(stack);
            return mc.isEmpty() ? Optional.empty() : Optional.<Object>of(mc);
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to convert portable item to native", t);
            return Optional.empty();
        }
    }

    @Override
    public boolean isSameItem(@Nullable Object nativeStack, @NotNull Identifier itemId) {
        if (!(nativeStack instanceof ItemStack) || itemId == null) return false;
        ItemStack mc = (ItemStack) nativeStack;
        if (mc.isEmpty()) return false;
        try {
            Identifier id = FabricIdentifiers.fromMinecraft(BuiltInRegistries.ITEM.getKey(mc.getItem()));
            return id.equals(itemId);
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to compare item " + itemId, t);
            return false;
        }
    }

    @Override
    public @NotNull Optional<Object> copyNative(@Nullable Object nativeStack) {
        if (!(nativeStack instanceof ItemStack)) return Optional.empty();
        try {
            return Optional.<Object>of(((ItemStack) nativeStack).copy());
        } catch (Throwable t) {
            Logger.get("PML").warn("Failed to copy item stack", t);
            return Optional.empty();
        }
    }
}
