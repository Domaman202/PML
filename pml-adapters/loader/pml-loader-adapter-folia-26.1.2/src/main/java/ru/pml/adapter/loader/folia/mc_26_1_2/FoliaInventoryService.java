package ru.pml.adapter.loader.folia.mc_26_1_2;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
import ru.pml.core.inventory.v1.AbstractInventoryService;
import ru.pml.api.inventory.v1.PlayerInventory;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.scheduler.v1.Scheduler;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Folia/Paper реализация {@link InventoryService}. */
final class FoliaInventoryService extends AbstractInventoryService {
    private final Scheduler scheduler;

    FoliaInventoryService(@NotNull Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public @NotNull Optional<PlayerInventory> inventory(@NotNull PlayerAudience player) {
        Player p = playerHandle(player);
        if (p == null) return Optional.empty();
        return Optional.of(new BukkitPlayerInventory(p, scheduler));
    }

    private static Player playerHandle(PlayerAudience player) {
        Object h = player.handle();
        return (h instanceof Player) ? (Player) h : null;
    }

    private static final class BukkitPlayerInventory implements PlayerInventory {
        private final Player player;
        private final Inventory inv;
        private final Scheduler scheduler;
        BukkitPlayerInventory(Player player, Scheduler scheduler) { this.player = player; this.inv = player.getInventory(); this.scheduler = scheduler; }

        private boolean owns() {
            try { return Bukkit.isOwnedByCurrentRegion(player); } catch (Throwable ignored) { return Bukkit.isPrimaryThread(); }
        }

        private void callSync(Runnable r) {
            if (owns()) { r.run(); return; }
            final CompletableFuture<Void> f = new CompletableFuture<Void>();
            scheduler.runAtEntity(player, () -> {
                try { r.run(); f.complete(null); }
                catch (Throwable t) { f.completeExceptionally(t); }
            });
            await(f);
        }

        private <T> T callSync(Callable<T> c, T fallback) {
            if (owns()) {
                try { return c.call(); } catch (RuntimeException e) { throw e; } catch (Exception e) { throw new RuntimeException(e); }
            }
            final CompletableFuture<T> f = new CompletableFuture<T>();
            scheduler.runAtEntity(player, () -> {
                try { f.complete(c.call()); }
                catch (Throwable t) { f.completeExceptionally(t); }
            });
            T v = await(f);
            return v == null ? fallback : v;
        }

        private static <T> T await(CompletableFuture<T> f) {
            try { return f.get(5, TimeUnit.SECONDS); }
            catch (RuntimeException e) { throw e; }
            catch (Exception e) { throw new RuntimeException("Inventory operation timed out/failed", e); }
        }

        @Override public int size() { return inv.getSize(); }

        @Override
        public @NotNull Optional<ru.pml.api.inventory.v1.ItemStack> get(final int slot) {
            if (slot < 0 || slot >= inv.getSize()) return Optional.empty();
            return callSync(() -> {
                ItemStack it = inv.getItem(slot);
                if (it == null || it.getType() == Material.AIR) return Optional.<ru.pml.api.inventory.v1.ItemStack>empty();
                return Optional.of(fromNative(it));
            }, Optional.<ru.pml.api.inventory.v1.ItemStack>empty());
        }

        @Override
        public void set(final int slot, final ru.pml.api.inventory.v1.ItemStack stack) {
            if (slot < 0 || slot >= inv.getSize()) return;
            callSync(() -> inv.setItem(slot, toNative(stack)));
        }

        @Override
        public boolean add(@NotNull final ru.pml.api.inventory.v1.ItemStack stack) {
            if (stack == null) return false;
            return callSync(() -> {
                int remaining = Math.max(1, stack.count());
                boolean anyInserted = false;
                int max = maxStackSize(stack);
                while (remaining > 0) {
                    int chunk = Math.min(remaining, max);
                    ItemStack b = toNative(stack, chunk);
                    if (b == null) break;
                    Map<Integer, ItemStack> left = inv.addItem(b);
                    int inserted = chunk - (left.isEmpty() ? 0 : left.values().iterator().next().getAmount());
                    if (inserted > 0) anyInserted = true;
                    if (!left.isEmpty()) break;
                    remaining -= chunk;
                }
                return Boolean.valueOf(anyInserted);
            }, Boolean.FALSE).booleanValue();
        }

        @Override
        public @NotNull List<Optional<ru.pml.api.inventory.v1.ItemStack>> contents() {
            return callSync(() -> {
                List<Optional<ru.pml.api.inventory.v1.ItemStack>> out = new ArrayList<Optional<ru.pml.api.inventory.v1.ItemStack>>(inv.getSize());
                for (int i = 0; i < inv.getSize(); i++) {
                    ItemStack it = inv.getItem(i);
                    if (it == null || it.getType() == Material.AIR) out.add(Optional.<ru.pml.api.inventory.v1.ItemStack>empty());
                    else out.add(Optional.of(fromNative(it)));
                }
                return out;
            }, java.util.Collections.<Optional<ru.pml.api.inventory.v1.ItemStack>>emptyList());
        }
    }

    static ItemStack toNative(ru.pml.api.inventory.v1.ItemStack stack) {
        return toNative(stack, stack == null ? 1 : stack.count());
    }

    static ItemStack toNative(ru.pml.api.inventory.v1.ItemStack stack, int amount) {
        if (stack == null) return null;
        Material mat = Material.matchMaterial(stack.id().toString());
        if (mat == null) mat = Material.matchMaterial("minecraft:" + stack.id().toString());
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

            try {
                if (stack.damage() != null && meta instanceof org.bukkit.inventory.meta.Damageable) {
                    ((org.bukkit.inventory.meta.Damageable) meta).setDamage(Math.max(0, stack.damage().intValue()));
                }
            } catch (Throwable ignored) {}
            try { meta.setUnbreakable(stack.unbreakable()); } catch (Throwable ignored) {}
            // v2: enchants (best-effort by NamespacedKey)
            try {
                for (Map.Entry<Identifier, Integer> e : stack.enchants().entrySet()) {
                    if (e.getKey() == null) continue;
                    org.bukkit.enchantments.Enchantment ench = org.bukkit.enchantments.Enchantment.getByKey(org.bukkit.NamespacedKey.fromString(e.getKey().toString()));
                    if (ench != null) meta.addEnchant(ench, e.getValue() == null ? 1 : Math.max(1, e.getValue().intValue()), true);
                }
            } catch (Throwable ignored) {}
            it.setItemMeta(meta);
        }

        return it;
    }

    static ru.pml.api.inventory.v1.ItemStack fromNative(ItemStack it) {
        String id = "minecraft:stone";
        try {
            if (it.getType().getKey() != null) id = it.getType().getKey().toString();
        } catch (Throwable ignored) {}
        ru.pml.api.inventory.v1.ItemStack.Builder b = ru.pml.api.inventory.v1.ItemStack.builder(id).count(Math.max(1, it.getAmount()));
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

            try { if (meta.isUnbreakable()) b.unbreakable(true); } catch (Throwable ignored) {}
            try {
                for (Map.Entry<org.bukkit.enchantments.Enchantment, Integer> e : meta.getEnchants().entrySet()) {
                    if (e.getKey() == null) continue;
                    String key = e.getKey().getKey() == null ? null : e.getKey().getKey().toString();
                    if (key != null) b.enchant(Identifier.of(key), e.getValue() == null ? 1 : Math.max(1, e.getValue().intValue()));
                }
            } catch (Throwable ignored) {}

        }
        try {
            if (it.getType() != null && it.getType().getMaxDurability() > 0 && meta instanceof org.bukkit.inventory.meta.Damageable) {
                int damage = ((org.bukkit.inventory.meta.Damageable) meta).getDamage();
                if (damage > 0) b.damage(Integer.valueOf(damage));
            }
        } catch (Throwable ignored) {}
        return b.build();
    }

    private static int maxStackSize(ru.pml.api.inventory.v1.ItemStack stack) {
        try {
            Material mat = Material.matchMaterial(stack == null ? "minecraft:stone" : stack.id().toString());
            if (mat == null) mat = Material.matchMaterial("minecraft:" + (stack == null ? "stone" : stack.id()));
            if (mat != null) return Math.max(1, mat.getMaxStackSize());
        } catch (Throwable ignored) {}
        return 64;
    }
}
