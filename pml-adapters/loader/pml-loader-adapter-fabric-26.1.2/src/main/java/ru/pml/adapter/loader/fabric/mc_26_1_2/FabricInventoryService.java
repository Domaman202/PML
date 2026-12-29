package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.inventory.v2.InventoryService;
import ru.pml.api.inventory.v2.PlayerInventory;
import ru.pml.api.server.v1.PlayerAudience;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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
        public @NotNull Optional<ru.pml.api.inventory.v2.ItemStack> get(int slot) {
            if (slot < 0 || slot >= size()) return Optional.empty();
            ItemStack it = player.getInventory().getItem(slot);
            if (it == null || it.isEmpty()) return Optional.empty();
            return Optional.of(fromMc(it));
        }

        @Override
        public void set(int slot, ru.pml.api.inventory.v2.ItemStack stack) {
            if (slot < 0 || slot >= size()) return;
            player.getInventory().setItem(slot, toMc(stack));
            player.containerMenu.broadcastChanges();
        }

        @Override
        public boolean add(@NotNull ru.pml.api.inventory.v2.ItemStack stack) {
            if (stack == null) return false;
            int remaining = Math.max(1, stack.amount());
            boolean anyInserted = false;
            while (remaining > 0) {
                int chunk = Math.min(remaining, maxStackSize(stack));
                ItemStack mc = toMc(stack, chunk);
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
        public @NotNull List<Optional<ru.pml.api.inventory.v2.ItemStack>> contents() {
            List<Optional<ru.pml.api.inventory.v2.ItemStack>> out = new ArrayList<Optional<ru.pml.api.inventory.v2.ItemStack>>(size());
            for (int i = 0; i < size(); i++) out.add(get(i));
            return out;
        }
    }

    static ItemStack toMc(ru.pml.api.inventory.v2.ItemStack stack) {
        return toMc(stack, stack == null ? 1 : stack.amount());
    }

    static ItemStack toMc(ru.pml.api.inventory.v2.ItemStack stack, int amount) {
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
        return out;
    }

    static ru.pml.api.inventory.v2.ItemStack fromMc(ItemStack it) {
        String id = "minecraft:stone";
        try {
            id = String.valueOf(BuiltInRegistries.ITEM.getKey(it.getItem()));
        } catch (Throwable ignored) {}
        return ru.pml.api.inventory.v2.ItemStack.builder(id).amount(it.getCount()).build();
    }

    private static int maxStackSize(ru.pml.api.inventory.v2.ItemStack stack) {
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
