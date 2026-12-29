package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.gui.v1.Menu;
import ru.pml.api.gui.v1.MenuClick;
import ru.pml.api.gui.v1.MenuItem;
import ru.pml.api.gui.v1.MenuService;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fabric реализация {@link MenuService} на базе серверного {@link ChestMenu}.
 */
final class FabricMenuService implements MenuService {
    private final Map<UUID, Menu> sessions = new ConcurrentHashMap<UUID, Menu>();

    @Override
    public boolean open(@NotNull PlayerAudience player, @NotNull Menu menu) {
        final ServerPlayer p = playerHandle(player);
        final Menu m = menu;
        try {
            SimpleContainer container = new SimpleContainer(m.size());
            for (MenuItem item : m.items().values()) {
                if (item.slot() < 0 || item.slot() >= m.size()) continue;
                container.setItem(item.slot(), toStack(item));
            }
            sessions.put(p.getUUID(), m);
            MenuType<ChestMenu> type = menuType(m.rows());
            p.openMenu(new SimpleMenuProvider((syncId, inv, pl) -> new PmlChestMenu(type, syncId, inv, container, m.rows(), m, p), FabricTexts.toMinecraft(m.title())));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void close(@NotNull PlayerAudience player) {
        final ServerPlayer p = playerHandle(player);
        sessions.remove(p.getUUID());
        try { p.closeContainer(); } catch (Throwable ignored) {}
    }

    private static MenuType<ChestMenu> menuType(int rows) {
        switch (Math.max(1, Math.min(6, rows))) {
            case 1: return MenuType.GENERIC_9x1;
            case 2: return MenuType.GENERIC_9x2;
            case 3: return MenuType.GENERIC_9x3;
            case 4: return MenuType.GENERIC_9x4;
            case 5: return MenuType.GENERIC_9x5;
            case 6:
            default: return MenuType.GENERIC_9x6;
        }
    }

    private static ItemStack toStack(MenuItem item) {
        ItemStack stack;
        try {
            Identifier id = Identifier.parse(item.itemId());
            stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        } catch (Throwable t) {
            stack = new ItemStack(Items.PAPER);
        }
        if (stack.isEmpty()) stack = new ItemStack(Items.PAPER);
        stack.setCount(Math.max(1, Math.min(64, item.amount())));
        try {
            stack.set(DataComponents.CUSTOM_NAME, FabricTexts.toMinecraft(item.name()));
        } catch (Throwable ignored) {}
        try {
            if (!item.lore().isEmpty()) {
                List<Component> lines = new ArrayList<Component>();
                for (Text line : item.lore()) lines.add(FabricTexts.toMinecraft(line == null ? Text.empty() : line));
                stack.set(DataComponents.LORE, new ItemLore(lines));
            }
        } catch (Throwable ignored) {}
        return stack;
    }

    private static ServerPlayer playerHandle(PlayerAudience player) {
        Object h = player.handle();
        if (h instanceof ServerPlayer) return (ServerPlayer) h;
        throw new IllegalArgumentException("Fabric PlayerAudience handle is not a ServerPlayer");
    }

    private static PlayerAudience wrapPlayer(final ServerPlayer p) {
        return new PlayerAudience() {
            @Override public void sendMessage(String message) { p.sendSystemMessage(Component.literal(message == null ? "" : message)); }
            @Override public void sendMessage(Text message) { p.sendSystemMessage(FabricTexts.toMinecraft(message)); }
            @Override public java.util.UUID uniqueId() { return p.getUUID(); }
            @Override public String name() { return p.getGameProfile().name(); }
            @Override public Object handle() { return p; }
            @Override public void closeInventory() { try { p.closeContainer(); } catch (Throwable ignored) {} }
            @Override public @NotNull java.util.Optional<ru.pml.api.server.v1.Position> position() {
                try {
                    net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) p.level();
                    String world = String.valueOf(level.dimension().identifier());
                    return java.util.Optional.of(new ru.pml.api.server.v1.Position(world, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
                } catch (Throwable t) { return java.util.Optional.empty(); }
            }
            @Override public @NotNull java.util.Optional<String> worldName() {
                try {
                    net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) p.level();
                    return java.util.Optional.of(String.valueOf(level.dimension().identifier()));
                } catch (Throwable t) { return java.util.Optional.empty(); }
            }
            @Override public boolean isOperator() {
                try {
                    net.minecraft.server.MinecraftServer srv = ((ServerLevel) p.level()).getServer();
                    if (srv == null) return false;
                    return srv.getPlayerList().isOp(new net.minecraft.server.players.NameAndId(p.getUUID(), p.getGameProfile().name()));
                } catch (Throwable t) { return false; }
            }
            @Override public void setOperator(boolean value) {
                try {
                    net.minecraft.server.MinecraftServer srv = ((ServerLevel) p.level()).getServer();
                    if (srv == null) return;
                    net.minecraft.server.players.NameAndId id = new net.minecraft.server.players.NameAndId(p.getUUID(), p.getGameProfile().name());
                    if (value) srv.getPlayerList().op(id); else srv.getPlayerList().deop(id);
                    srv.getPlayerList().sendPlayerPermissionLevel(p);
                } catch (Throwable ignored) { }
            }
        };
    }

    private static MenuClick.ClickType mapClick(ContainerInput type, int button) {
        if (type == ContainerInput.QUICK_MOVE) return button == 1 ? MenuClick.ClickType.SHIFT_RIGHT : MenuClick.ClickType.SHIFT_LEFT;
        if (type == ContainerInput.PICKUP) return button == 1 ? MenuClick.ClickType.RIGHT : MenuClick.ClickType.LEFT;
        if (type == ContainerInput.CLONE) return MenuClick.ClickType.MIDDLE;
        if (type == ContainerInput.THROW) return MenuClick.ClickType.DROP;
        if (type == ContainerInput.SWAP) return MenuClick.ClickType.NUMBER_KEY;
        return MenuClick.ClickType.OTHER;
    }

    private final class PmlChestMenu extends ChestMenu {
        private final Menu menu;
        private final ServerPlayer viewer;

        PmlChestMenu(MenuType<?> type, int syncId, Inventory playerInv, SimpleContainer container, int rows, Menu menu, ServerPlayer viewer) {
            super(type, syncId, playerInv, container, rows);
            this.menu = menu;
            this.viewer = viewer;
        }

        @Override
        public void clicked(int slot, int button, ContainerInput input, Player player) {
            if (slot >= 0 && slot < menu.size()) {
                MenuItem item = menu.items().get(Integer.valueOf(slot));
                if (item != null && item.onClick() != null) {
                    MenuClick.ClickType ct = mapClick(input, button);
                    PlayerAudience audience = wrapPlayer(viewer);
                    try {
                        item.onClick().accept(new MenuClick() {
                            @Override public @NotNull PlayerAudience player() { return audience; }
                            @Override public int slot() { return slot; }
                            @Override public @NotNull ClickType type() { return ct; }
                            @Override public void close() { FabricMenuService.this.close(audience); }
                        });
                    } catch (Throwable ignored) {}
                }
                this.broadcastChanges();
                return; // cancel GUI slot interaction
            }
            // Prevent shift-click moving player items into GUI container.
            if (input == ContainerInput.QUICK_MOVE) {
                this.broadcastChanges();
                return;
            }
            super.clicked(slot, button, input, player);
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            // Prevent item extraction/moves from menu.
            return ItemStack.EMPTY;
        }

        @Override
        public void removed(Player player) {
            super.removed(player);
            sessions.remove(viewer.getUUID());
        }
    }
}
