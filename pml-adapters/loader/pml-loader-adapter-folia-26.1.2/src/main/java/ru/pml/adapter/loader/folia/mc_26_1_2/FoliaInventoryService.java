package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v1.InventoryService;
import ru.pml.api.inventory.v1.PlayerInventory;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.Map;

/** Folia/Paper реализация {@link InventoryService}. */
final class FoliaInventoryService implements InventoryService {

    @Override
    public @NotNull Optional<PlayerInventory> inventory(@NotNull PlayerAudience player) {
        Player p = playerHandle(player);
        if (p == null) return Optional.empty();
        return Optional.of(new BukkitPlayerInventory(p.getInventory()));
    }

    private static Player playerHandle(PlayerAudience player) {
        Object h = player.handle();
        return (h instanceof Player) ? (Player) h : null;
    }

    private static final class BukkitPlayerInventory implements PlayerInventory {
        private final Inventory inv;
        BukkitPlayerInventory(Inventory inv) { this.inv = inv; }

        @Override public int size() { return inv.getSize(); }

        @Override
        public @NotNull Optional<ru.pml.api.inventory.v1.ItemStack> get(int slot) {
            if (slot < 0 || slot >= inv.getSize()) return Optional.empty();
            ItemStack it = inv.getItem(slot);
            if (it == null || it.getType() == Material.AIR) return Optional.empty();
            return Optional.of(fromBukkit(it));
        }

        @Override
        public void set(int slot, ru.pml.api.inventory.v1.ItemStack stack) {
            if (slot < 0 || slot >= inv.getSize()) return;
            inv.setItem(slot, toBukkit(stack));
        }

        @Override
        public boolean add(@NotNull ru.pml.api.inventory.v1.ItemStack stack) {
            if (stack == null) return false;
            int remaining = Math.max(1, stack.amount());
            boolean anyInserted = false;
            int max = maxStackSize(stack);
            while (remaining > 0) {
                int chunk = Math.min(remaining, max);
                ItemStack b = toBukkit(stack, chunk);
                if (b == null) break;
                Map<Integer, ItemStack> left = inv.addItem(b);
                int inserted = chunk - (left.isEmpty() ? 0 : left.values().iterator().next().getAmount());
                if (inserted > 0) anyInserted = true;
                if (!left.isEmpty()) break;
                remaining -= chunk;
            }
            return anyInserted;
        }

        @Override
        public @NotNull List<Optional<ru.pml.api.inventory.v1.ItemStack>> contents() {
            List<Optional<ru.pml.api.inventory.v1.ItemStack>> out = new ArrayList<Optional<ru.pml.api.inventory.v1.ItemStack>>(inv.getSize());
            for (int i = 0; i < inv.getSize(); i++) out.add(get(i));
            return out;
        }
    }

    static ItemStack toBukkit(ru.pml.api.inventory.v1.ItemStack stack) {
        return toBukkit(stack, stack == null ? 1 : stack.amount());
    }

    static ItemStack toBukkit(ru.pml.api.inventory.v1.ItemStack stack, int amount) {
        if (stack == null) return null;
        Material mat = Material.matchMaterial(stack.itemId());
        if (mat == null) mat = Material.matchMaterial("minecraft:" + stack.itemId());
        if (mat == null) mat = Material.PAPER;
        ItemStack it = new ItemStack(mat, Math.max(1, Math.min(maxStackSize(stack), amount)));
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            if (stack.name() != null) {
                try { meta.displayName(FoliaTexts.toAdventure(stack.name())); }
                catch (Throwable t) { meta.setDisplayName(stack.name().toPlain()); }
            }
            if (!stack.lore().isEmpty()) {
                try {
                    List<net.kyori.adventure.text.Component> lore = new ArrayList<net.kyori.adventure.text.Component>();
                    for (Text line : stack.lore()) lore.add(FoliaTexts.toAdventure(line == null ? Text.empty() : line));
                    meta.lore(lore);
                } catch (Throwable t) {
                    List<String> lore = new ArrayList<String>();
                    for (Text line : stack.lore()) lore.add(line == null ? "" : line.toPlain());
                    meta.setLore(lore);
                }
            }
            // v2: glint
            try {
                if (stack.glint()) meta.setEnchantmentGlintOverride(Boolean.TRUE);
            } catch (Throwable ignored) {}
            // v2: custom model data
            try {
                if (stack.customModelData() != null) meta.setCustomModelData(Integer.valueOf(stack.customModelData().intValue()));
            } catch (Throwable ignored) {}
            // v2: enchants (best-effort by NamespacedKey)
            try {
                for (Map.Entry<String, Integer> e : stack.enchants().entrySet()) {
                    if (e.getKey() == null) continue;
                    org.bukkit.enchantments.Enchantment ench = org.bukkit.enchantments.Enchantment.getByKey(org.bukkit.NamespacedKey.fromString(e.getKey()));
                    if (ench != null) meta.addEnchant(ench, e.getValue() == null ? 1 : Math.max(1, e.getValue().intValue()), true);
                }
            } catch (Throwable ignored) {}
            it.setItemMeta(meta);
        }
        // v2: components fallback - если есть кастомные компоненты, сохраняем как PDC строки (best-effort).
        try {
            if (!stack.components().isEmpty()) {
                ItemMeta m2 = it.getItemMeta();
                if (m2 != null) {
                    org.bukkit.persistence.PersistentDataContainer pdc = m2.getPersistentDataContainer();
                    for (Map.Entry<String, String> e : stack.components().entrySet()) {
                        if (e.getKey() == null || e.getValue() == null) continue;
                        org.bukkit.NamespacedKey key = org.bukkit.NamespacedKey.fromString(e.getKey().contains(":") ? e.getKey() : ("pml:" + e.getKey().toLowerCase(Locale.ROOT).replace(' ', '_')));
                        if (key != null) pdc.set(key, org.bukkit.persistence.PersistentDataType.STRING, e.getValue());
                    }
                    it.setItemMeta(m2);
                }
            }
        } catch (Throwable ignored) {}
        return it;
    }

    static ru.pml.api.inventory.v1.ItemStack fromBukkit(ItemStack it) {
        String id = "minecraft:stone";
        try {
            if (it.getType().getKey() != null) id = it.getType().getKey().toString();
        } catch (Throwable ignored) {}
        ru.pml.api.inventory.v1.ItemStack.Builder b = ru.pml.api.inventory.v1.ItemStack.builder(id).amount(Math.max(1, it.getAmount()));
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            try {
                net.kyori.adventure.text.Component dn = meta.displayName();
                if (dn != null) b.name(FoliaTexts.fromAdventure(dn));
                else if (meta.hasDisplayName()) b.name(Text.literal(meta.getDisplayName()));
            } catch (Throwable t) {
                try { if (meta.hasDisplayName()) b.name(Text.literal(meta.getDisplayName())); } catch (Throwable ignored) {}
            }
            try {
                List<net.kyori.adventure.text.Component> lore = meta.lore();
                if (lore != null && !lore.isEmpty()) {
                    List<Text> out = new ArrayList<Text>();
                    for (net.kyori.adventure.text.Component line : lore) out.add(line == null ? Text.empty() : FoliaTexts.fromAdventure(line));
                    b.lore(out);
                } else if (meta.hasLore()) {
                    List<String> legacy = meta.getLore();
                    if (legacy != null) {
                        List<Text> out = new ArrayList<Text>();
                        for (String line : legacy) out.add(Text.literal(line == null ? "" : line));
                        b.lore(out);
                    }
                }
            } catch (Throwable ignored) {}
            try {
                if (meta.hasCustomModelData()) b.customModelData(Integer.valueOf(meta.getCustomModelData()));
            } catch (Throwable ignored) {}
            try {
                Boolean glint = meta.getEnchantmentGlintOverride();
                if (glint != null) b.glint(glint.booleanValue());
            } catch (Throwable ignored) {}
            try {
                for (Map.Entry<org.bukkit.enchantments.Enchantment, Integer> e : meta.getEnchants().entrySet()) {
                    if (e.getKey() == null) continue;
                    String key = e.getKey().getKey() == null ? null : e.getKey().getKey().toString();
                    if (key != null) b.enchant(key, e.getValue() == null ? 1 : Math.max(1, e.getValue().intValue()));
                }
            } catch (Throwable ignored) {}
            try {
                org.bukkit.persistence.PersistentDataContainer pdc = meta.getPersistentDataContainer();
                for (org.bukkit.NamespacedKey k : pdc.getKeys()) {
                    if (k == null) continue;
                    try {
                        String v = pdc.get(k, org.bukkit.persistence.PersistentDataType.STRING);
                        if (v != null) b.component(k.toString(), v);
                    } catch (Throwable ignoredOne) {}
                }
            } catch (Throwable ignored) {}
        }
        // common meta components
        try {
            if (it.getType() != null && it.getType().getMaxDurability() > 0 && meta instanceof org.bukkit.inventory.meta.Damageable) {
                int damage = ((org.bukkit.inventory.meta.Damageable) meta).getDamage();
                if (damage > 0) b.component("minecraft:damage", String.valueOf(damage));
            }
        } catch (Throwable ignored) {}
        return b.build();
    }

    private static int maxStackSize(ru.pml.api.inventory.v1.ItemStack stack) {
        try {
            Material mat = Material.matchMaterial(stack == null ? "stone" : stack.itemId());
            if (mat == null) mat = Material.matchMaterial("minecraft:" + (stack == null ? "stone" : stack.itemId()));
            if (mat != null) return Math.max(1, mat.getMaxStackSize());
        } catch (Throwable ignored) {}
        return 64;
    }
}
