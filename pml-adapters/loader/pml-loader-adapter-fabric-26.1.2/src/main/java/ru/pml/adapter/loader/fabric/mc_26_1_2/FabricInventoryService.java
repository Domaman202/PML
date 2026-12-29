package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v1.InventoryService;
import ru.pml.api.inventory.v1.PlayerInventory;
import ru.pml.api.server.v1.PlayerAudience;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/** Fabric реализация {@link InventoryService}. */
final class FabricInventoryService implements InventoryService {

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
            return Optional.of(fromMc(it));
        }

        @Override
        public void set(int slot, ru.pml.api.inventory.v1.ItemStack stack) {
            if (slot < 0 || slot >= size()) return;
            player.getInventory().setItem(slot, toMc(stack, player.level().registryAccess()));
            player.containerMenu.broadcastChanges();
        }

        @Override
        public boolean add(@NotNull ru.pml.api.inventory.v1.ItemStack stack) {
            if (stack == null) return false;
            int remaining = Math.max(1, stack.amount());
            boolean anyInserted = false;
            while (remaining > 0) {
                int chunk = Math.min(remaining, maxStackSize(stack));
                ItemStack mc = toMc(stack, chunk, player.level().registryAccess());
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

    static ItemStack toMc(ru.pml.api.inventory.v1.ItemStack stack) {
        return toMc(stack, stack == null ? 1 : stack.amount(), null);
    }

    static ItemStack toMc(ru.pml.api.inventory.v1.ItemStack stack, int amount) {
        return toMc(stack, amount, null);
    }

    static ItemStack toMc(ru.pml.api.inventory.v1.ItemStack stack, net.minecraft.core.RegistryAccess registryAccess) {
        return toMc(stack, stack == null ? 1 : stack.amount(), registryAccess);
    }

    static ItemStack toMc(ru.pml.api.inventory.v1.ItemStack stack, int amount, net.minecraft.core.RegistryAccess registryAccess) {
        if (stack == null) return ItemStack.EMPTY;
        ItemStack out;
        try {
            Identifier id = Identifier.parse(stack.itemId());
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
        // v2: glint
        try {
            if (stack.glint()) out.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        } catch (Throwable ignored) {}
        // v2: custom model data (best-effort for current MC components API)
        try {
            if (stack.customModelData() != null) {
                // 1.21+ CustomModelData may differ by mapping; keep safe no-op if unavailable.
                out.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                        new net.minecraft.world.item.component.CustomModelData(Collections.singletonList(Float.valueOf(stack.customModelData().floatValue())),
                                Collections.<Boolean>emptyList(),
                                Collections.<String>emptyList(),
                                Collections.<Integer>emptyList()));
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
                        for (Map.Entry<String, Integer> e : stack.enchants().entrySet()) {
                            if (e.getKey() == null || e.getKey().trim().isEmpty()) continue;
                            Identifier eid = Identifier.tryParse(e.getKey().trim());
                            if (eid == null) eid = Identifier.tryParse("minecraft:" + e.getKey().trim().toLowerCase(Locale.ROOT));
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
                if (!applied && !stack.glint()) {
                    out.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
                }
            }
        } catch (Throwable ignored) {}
        try {
            for (Map.Entry<String, String> e : stack.components().entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                String key = e.getKey().trim().toLowerCase(Locale.ROOT);
                String val = e.getValue().trim();
                try {
                    if ("minecraft:damage".equals(key) || "damage".equals(key)) {
                        out.set(net.minecraft.core.component.DataComponents.DAMAGE, Integer.valueOf(Integer.parseInt(val)));
                    } else if ("minecraft:max_stack_size".equals(key) || "max_stack_size".equals(key)) {
                        out.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, Integer.valueOf(Math.max(1, Integer.parseInt(val))));
                    } else if ("minecraft:unbreakable".equals(key) || "unbreakable".equals(key)) {
                        if ("true".equalsIgnoreCase(val) || "1".equals(val)) out.set(net.minecraft.core.component.DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
                    } else if ("minecraft:item_name".equals(key) || "item_name".equals(key)) {
                        out.set(net.minecraft.core.component.DataComponents.ITEM_NAME, net.minecraft.network.chat.Component.literal(val));
                    } else if ("minecraft:rarity".equals(key) || "rarity".equals(key)) {
                        for (net.minecraft.world.item.Rarity r : net.minecraft.world.item.Rarity.values()) {
                            if (r.name().equalsIgnoreCase(val)) { out.set(net.minecraft.core.component.DataComponents.RARITY, r); break; }
                        }
                    } else if ("minecraft:enchantment_glint_override".equals(key) || "enchantment_glint_override".equals(key) || "glint".equals(key)) {
                        out.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.valueOf("true".equalsIgnoreCase(val) || "1".equals(val)));
                    } else if ("minecraft:custom_model_data".equals(key) || "custom_model_data".equals(key)) {
                        out.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                                new net.minecraft.world.item.component.CustomModelData(Collections.singletonList(Float.valueOf(Float.parseFloat(val))),
                                        Collections.<Boolean>emptyList(),
                                        Collections.<String>emptyList(),
                                        Collections.<Integer>emptyList()));
                    }
                } catch (Throwable ignoredOne) {}
            }
        } catch (Throwable ignored) {}
        try {
            if (!stack.enchants().isEmpty() || !stack.components().isEmpty()) {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                net.minecraft.nbt.CompoundTag ench = new net.minecraft.nbt.CompoundTag();
                for (Map.Entry<String, Integer> e : stack.enchants().entrySet()) {
                    if (e.getKey() == null) continue;
                    ench.putInt(e.getKey(), e.getValue() == null ? 1 : Math.max(1, e.getValue().intValue()));
                }
                if (!ench.isEmpty()) tag.put("pml_enchants", ench);
                net.minecraft.nbt.CompoundTag comps = new net.minecraft.nbt.CompoundTag();
                for (Map.Entry<String, String> e : stack.components().entrySet()) {
                    if (e.getKey() == null || e.getValue() == null) continue;
                    comps.putString(e.getKey(), e.getValue());
                }
                if (!comps.isEmpty()) tag.put("pml_components", comps);
                if (!tag.isEmpty()) {
                    out.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
                }
            }
        } catch (Throwable ignored) {}
        return out;
    }

    static ru.pml.api.inventory.v1.ItemStack fromMc(ItemStack it) {
        String id = "minecraft:stone";
        try {
            id = String.valueOf(BuiltInRegistries.ITEM.getKey(it.getItem()));
        } catch (Throwable ignored) {}
        ru.pml.api.inventory.v1.ItemStack.Builder b = ru.pml.api.inventory.v1.ItemStack.builder(id).amount(Math.max(1, it.getCount()));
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
            Boolean glint = it.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
            if (glint != null) b.glint(glint.booleanValue());
        } catch (Throwable ignored) {}
        try {
            net.minecraft.world.item.component.CustomModelData cmd = it.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
            if (cmd != null && cmd.floats() != null && !cmd.floats().isEmpty()) {
                Float f = cmd.floats().get(0);
                if (f != null) b.customModelData(Integer.valueOf(Math.round(f.floatValue())));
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
                        if (key != null && !"null".equals(key) && !key.trim().isEmpty()) b.enchant(key, Math.max(1, lvl));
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
                            try { b.enchant(k, Math.max(1, ench.getInt(k).orElse(1))); } catch (Throwable ignored2) {}
                        }
                    }
                }
                if (tag.contains("pml_components")) {
                    net.minecraft.nbt.CompoundTag comps = tag.getCompound("pml_components").orElse(null);
                    if (comps != null) {
                        for (String k : comps.keySet()) {
                            try { String v = comps.getString(k).orElse(null); if (v != null) b.component(k, v); } catch (Throwable ignored2) {}
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        // best-effort common components
        try {
            Integer damage = it.get(net.minecraft.core.component.DataComponents.DAMAGE);
            if (damage != null) b.component("minecraft:damage", String.valueOf(damage));
        } catch (Throwable ignored) {}
        try {
            Integer mss = it.get(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE);
            if (mss != null) b.component("minecraft:max_stack_size", String.valueOf(mss));
        } catch (Throwable ignored) {}
        try {
            Object unbreakable = it.get(net.minecraft.core.component.DataComponents.UNBREAKABLE);
            if (unbreakable != null) b.component("minecraft:unbreakable", "true");
        } catch (Throwable ignored) {}
        try {
            net.minecraft.network.chat.Component itemName = it.get(net.minecraft.core.component.DataComponents.ITEM_NAME);
            if (itemName != null) b.component("minecraft:item_name", itemName.getString());
        } catch (Throwable ignored) {}
        try {
            net.minecraft.world.item.Rarity rarity = it.get(net.minecraft.core.component.DataComponents.RARITY);
            if (rarity != null) b.component("minecraft:rarity", rarity.name().toLowerCase(Locale.ROOT));
        } catch (Throwable ignored) {}
        return b.build();
    }

    private static int maxStackSize(ru.pml.api.inventory.v1.ItemStack stack) {
        try {
            Identifier id = Identifier.parse(stack.itemId());
            ItemStack probe = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            int m = probe.getMaxStackSize();
            return m > 0 ? m : 64;
        } catch (Throwable t) {
            return 64;
        }
    }
}
