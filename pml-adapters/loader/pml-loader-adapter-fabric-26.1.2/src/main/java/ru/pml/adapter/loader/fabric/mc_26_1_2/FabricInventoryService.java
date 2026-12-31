package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import ru.pml.core.inventory.v1.AbstractInventoryService;
import ru.pml.api.inventory.v1.PlayerInventory;
import ru.pml.api.server.v1.PlayerAudience;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/** Fabric реализация {@link InventoryService}. */
final class FabricInventoryService extends AbstractInventoryService {

    @Override
    public @NotNull Optional<PlayerInventory> inventory(@NotNull PlayerAudience player) {
        ServerPlayer p = playerHandle(player);
        if (p == null) return Optional.empty();
        return Optional.of(new FabricPlayerInventory(p));
    }

    private static ServerPlayer playerHandle(PlayerAudience player) {
        Object h = player.handle();
        return (h instanceof ServerPlayer) ? (ServerPlayer) h : null;
    }

    private static final class FabricPlayerInventory implements PlayerInventory {
        private final ServerPlayer player;
        FabricPlayerInventory(ServerPlayer player) { this.player = player; }

        @Override
        public int size() {
            return player.getInventory().getContainerSize();
        }

        @Override
        public @NotNull Optional<ru.pml.api.inventory.v1.ItemStack> get(int slot) {
            if (slot < 0 || slot >= size()) return Optional.empty();
            ItemStack it = player.getInventory().getItem(slot);
            if (it == null || it.isEmpty()) return Optional.empty();
            return Optional.of(fromNative(it));
        }

        @Override
        public void set(int slot, ru.pml.api.inventory.v1.ItemStack stack) {
            if (slot < 0 || slot >= size()) return;
            player.getInventory().setItem(slot, toNative(stack, player.level().registryAccess()));
            player.containerMenu.broadcastChanges();
        }

        @Override
        public boolean add(@NotNull ru.pml.api.inventory.v1.ItemStack stack) {
            if (stack == null) return false;
            int remaining = Math.max(1, stack.count());
            boolean anyInserted = false;
            while (remaining > 0) {
                int chunk = Math.min(remaining, maxStackSize(stack));
                ItemStack mc = toNative(stack, chunk, player.level().registryAccess());
                if (mc.isEmpty()) break;
                int before = mc.getCount();
                player.getInventory().add(mc);
                int inserted = before - mc.getCount();
                if (inserted > 0) anyInserted = true;
                if (!mc.isEmpty()) break; // inventory full
                remaining -= chunk;
            }
            player.containerMenu.broadcastChanges();
            return anyInserted;
        }

        @Override
        public @NotNull List<Optional<ru.pml.api.inventory.v1.ItemStack>> contents() {
            List<Optional<ru.pml.api.inventory.v1.ItemStack>> out = new ArrayList<Optional<ru.pml.api.inventory.v1.ItemStack>>(size());
            for (int i = 0; i < size(); i++) out.add(get(i));
            return out;
        }
    }

    static ItemStack toNative(ru.pml.api.inventory.v1.ItemStack stack) {
        return toNative(stack, stack == null ? 1 : stack.count(), null);
    }

    static ItemStack toNative(ru.pml.api.inventory.v1.ItemStack stack, int amount) {
        return toNative(stack, amount, null);
    }

    static ItemStack toNative(ru.pml.api.inventory.v1.ItemStack stack, net.minecraft.core.RegistryAccess registryAccess) {
        return toNative(stack, stack == null ? 1 : stack.count(), registryAccess);
    }

    static ItemStack toNative(ru.pml.api.inventory.v1.ItemStack stack, int amount, net.minecraft.core.RegistryAccess registryAccess) {
        if (stack == null) return ItemStack.EMPTY;
        ItemStack out;
        try {
            Identifier id = FabricIdentifiers.toMinecraft(stack.id());
            out = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        } catch (Throwable t) {
            out = new ItemStack(Items.PAPER);
        }
        if (out.isEmpty()) out = new ItemStack(Items.PAPER);
        out.setCount(Math.max(1, Math.min(maxStackSize(stack), amount)));
        try {
            if (stack.name() != null) out.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, FabricTexts.toMinecraft(stack.name()));
        } catch (Throwable ignored) {}
        try {
            if (!stack.lore().isEmpty()) {
                List<net.minecraft.network.chat.Component> lines = new ArrayList<net.minecraft.network.chat.Component>();
                for (ru.pml.api.text.v1.Text line : stack.lore()) lines.add(FabricTexts.toMinecraft(line == null ? ru.pml.api.text.v1.Text.empty() : line));
                out.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(lines));
            }
        } catch (Throwable ignored) {}

        // v2: enchants -> нативный компонент ENCHANTMENTS через registryAccess (MC 26.1.2 data-driven).
        try {
            if (!stack.enchants().isEmpty()) {
                boolean applied = false;
                if (registryAccess != null) {
                    try {
                        var reg = registryAccess.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
                        net.minecraft.world.item.enchantment.ItemEnchantments.Mutable mutable =
                                new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                        for (Map.Entry<ru.pml.api.base.Identifier, Integer> e : stack.enchants().entrySet()) {
                            if (e.getKey() == null) continue;
                            Identifier eid = null;
                            try { eid = FabricIdentifiers.toMinecraft(e.getKey()); } catch (Throwable ignoredParse) {}
                            if (eid == null) continue;
                            Optional<net.minecraft.core.Holder.Reference<net.minecraft.world.item.enchantment.Enchantment>> holder =
                                    reg.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, eid));
                            if (holder.isPresent()) {
                                mutable.set(holder.get(), e.getValue() == null ? 1 : Math.max(1, e.getValue().intValue()));
                                applied = true;
                            }
                        }
                        if (applied) {
                            out.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, mutable.toImmutable());
                        }
                    } catch (Throwable ignoredRegistry) {}
                }
                if (!applied) {
                    // no visible fallback in universal subset
                }
            }
        } catch (Throwable ignored) {}
        try {
            if (stack.damage() != null) out.set(net.minecraft.core.component.DataComponents.DAMAGE, Integer.valueOf(Math.max(0, stack.damage().intValue())));
        } catch (Throwable ignored) {}
        try {
            if (stack.unbreakable()) out.set(net.minecraft.core.component.DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        } catch (Throwable ignored) {}

        return out;
    }

    static ru.pml.api.inventory.v1.ItemStack fromNative(ItemStack it) {
        ru.pml.api.base.Identifier id = ru.pml.api.base.Identifier.mc("stone");
        try {
            id = FabricIdentifiers.fromMinecraft(BuiltInRegistries.ITEM.getKey(it.getItem()));
        } catch (Throwable ignored) {}
        ru.pml.api.inventory.v1.ItemStack.Builder b = ru.pml.api.inventory.v1.ItemStack.builder(id).count(Math.max(1, it.getCount()));
        try {
            net.minecraft.network.chat.Component name = it.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
            if (name != null) b.name(FabricTexts.fromMinecraft(name));
        } catch (Throwable ignored) {}
        try {
            net.minecraft.world.item.component.ItemLore lore = it.get(net.minecraft.core.component.DataComponents.LORE);
            if (lore != null && !lore.lines().isEmpty()) {
                List<ru.pml.api.text.v1.Text> lines = new ArrayList<ru.pml.api.text.v1.Text>();
                for (net.minecraft.network.chat.Component line : lore.lines()) {
                    lines.add(line == null ? ru.pml.api.text.v1.Text.empty() : FabricTexts.fromMinecraft(line));
                }
                b.lore(lines);
            }
        } catch (Throwable ignored) {}

        try {
            net.minecraft.world.item.enchantment.ItemEnchantments ench = it.get(net.minecraft.core.component.DataComponents.ENCHANTMENTS);
            if (ench == null) ench = it.get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);
            if (ench != null) {
                for (var entry : ench.entrySet()) {
                    try {
                        var holder = entry.getKey();
                        int lvl = entry.getIntValue();
                        String key = null;
                        try { key = String.valueOf(holder.unwrapKey().map(k -> k.identifier().toString()).orElse(null)); } catch (Throwable ignored2) {}
                        if (key == null || "null".equals(key) || key.trim().isEmpty()) {
                            try { key = String.valueOf(holder.getRegisteredName()); } catch (Throwable ignored2) {}
                        }
                        if (key != null && !"null".equals(key) && !key.trim().isEmpty()) b.enchant(ru.pml.api.base.Identifier.of(key), Math.max(1, lvl));
                    } catch (Throwable ignoredEntry) {}
                }
            }
        } catch (Throwable ignored) {}
        try {
            net.minecraft.world.item.component.CustomData cd = it.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (cd != null) {
                net.minecraft.nbt.CompoundTag tag = cd.copyTag();
                if (tag.contains("pml_enchants")) {
                    net.minecraft.nbt.CompoundTag ench = tag.getCompound("pml_enchants").orElse(null);
                    if (ench != null) {
                        for (String k : ench.keySet()) {
                            try { b.enchant(ru.pml.api.base.Identifier.of(k), Math.max(1, ench.getInt(k).orElse(1))); } catch (Throwable ignored2) {}
                        }
                    }
                }

            }
        } catch (Throwable ignored) {}
        try {
            Integer damage = it.get(net.minecraft.core.component.DataComponents.DAMAGE);
            if (damage != null) b.damage(damage);
        } catch (Throwable ignored) {}
        try {
            Object unbreakable = it.get(net.minecraft.core.component.DataComponents.UNBREAKABLE);
            if (unbreakable != null) b.unbreakable(true);
        } catch (Throwable ignored) {}
        return b.build();
    }

    private static int maxStackSize(ru.pml.api.inventory.v1.ItemStack stack) {
        try {
            Identifier id = FabricIdentifiers.toMinecraft(stack == null ? ru.pml.api.base.Identifier.mc("stone") : stack.id());
            ItemStack probe = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            int m = probe.getMaxStackSize();
            return m > 0 ? m : 64;
        } catch (Throwable t) {
            return 64;
        }
    }
}
