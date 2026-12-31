package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.core.item.v1.AbstractItemService;

import java.util.Optional;

final class FoliaItemService extends AbstractItemService {
    @Override
    public boolean isEmpty(@Nullable Object nativeStack) {
        if (nativeStack == null) return true;
        if (nativeStack instanceof ItemStack) {
            ItemStack it = (ItemStack) nativeStack;
            return it.getType() == Material.AIR || it.getAmount() <= 0;
        }
        return true;
    }

    @Override
    public boolean isAir(@NotNull Identifier itemId) {
        if (itemId == null) return true;
        try {
            Material mat = Material.matchMaterial(itemId.toString());
            if (mat == null) mat = Material.matchMaterial("minecraft:" + itemId.toString());
            return mat == null || mat == Material.AIR || super.isAir(itemId);
        } catch (Throwable t) {
            return super.isAir(itemId);
        }
    }

    @Override
    public int maxStackSize(@NotNull Identifier itemId) {
        try {
            Material mat = Material.matchMaterial(itemId.toString());
            if (mat == null) mat = Material.matchMaterial("minecraft:" + itemId.toString());
            if (mat != null) return Math.max(1, mat.getMaxStackSize());
        } catch (Throwable ignored) {}
        return 64;
    }

    @Override
    public @NotNull Optional<ru.pml.api.inventory.v1.ItemStack> toPortable(@Nullable Object nativeStack) {
        if (!(nativeStack instanceof ItemStack)) return Optional.empty();
        ItemStack it = (ItemStack) nativeStack;
        if (it.getType() == Material.AIR || it.getAmount() <= 0) return Optional.empty();
        try { return Optional.of(FoliaInventoryService.fromNative(it)); }
        catch (Throwable t) { return Optional.empty(); }
    }

    @Override
    public @NotNull Optional<Object> toNative(@Nullable ru.pml.api.inventory.v1.ItemStack stack) {
        if (stack == null || isEmpty(stack)) return Optional.empty();
        try {
            ItemStack it = FoliaInventoryService.toNative(stack);
            return it == null ? Optional.empty() : Optional.<Object>of(it);
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    @Override
    public boolean isSameItem(@Nullable Object nativeStack, @NotNull Identifier itemId) {
        if (!(nativeStack instanceof ItemStack) || itemId == null) return false;
        ItemStack it = (ItemStack) nativeStack;
        try {
            if (it.getType().getKey() == null) return false;
            return Identifier.of(it.getType().getKey().toString()).equals(itemId);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public @NotNull Optional<Object> copyNative(@Nullable Object nativeStack) {
        if (!(nativeStack instanceof ItemStack)) return Optional.empty();
        try { return Optional.<Object>of(((ItemStack) nativeStack).clone()); }
        catch (Throwable t) { return Optional.empty(); }
    }
}
