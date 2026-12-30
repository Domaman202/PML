package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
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
import ru.pml.api.gui.v1.MenuHandle;
import ru.pml.api.gui.v1.MenuRules;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Fabric реализация {@link MenuService} на базе серверного {@link ChestMenu}.
 */
final class FabricMenuService implements MenuService {
    private static final class Session {
        final Menu menu;
        final SimpleContainer container;
        volatile ru.pml.api.gui.v1.SimplePagedMenuHandle handle;
        final java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean(false);
        Session(Menu menu, SimpleContainer container) { this.menu = menu; this.container = container; }
    }
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<UUID, Session>();
    private final Map<UUID, String> lastClicks = new ConcurrentHashMap<UUID, String>();
    private final Map<UUID, Long> lastClickNs = new ConcurrentHashMap<UUID, Long>();

    @Override
    public boolean open(@NotNull PlayerAudience player, @NotNull Menu menu) {
        return openMenu(player, menu).isPresent();
    }

    @Override
    public @NotNull Optional<MenuHandle> openMenu(@NotNull PlayerAudience player, @NotNull Menu menu) {
        final ServerPlayer p = playerHandle(player);
        final Menu m = menu;
        final Session session = new Session(m, new SimpleContainer(m.size()));
        try {
            SimpleContainer container = session.container;
            for (MenuItem item : m.items().values()) {
                if (item.slot() < 0 || item.slot() >= m.size()) continue;
                container.setItem(item.slot(), toStack(item));
            }
            if (m.filler() != null) {
                for (int i = 0; i < container.getContainerSize(); i++) {
                    if (container.getItem(i).isEmpty()) container.setItem(i, toStack(m.filler()));
                }
            }
            sessions.put(p.getUUID(), session);
            MenuType<ChestMenu> type = menuType(m.rows());
            p.openMenu(new SimpleMenuProvider((syncId, inv, pl) -> new PmlChestMenu(type, syncId, inv, container, m.rows(), m, p), FabricTexts.toMinecraft(m.title())));
            MenuHandle base = new MenuHandle() {
                @Override public @NotNull PlayerAudience player() { return player; }
                @Override public void update() {
                    try { if (sessions.get(p.getUUID()) == session && p.containerMenu instanceof PmlChestMenu) p.containerMenu.broadcastChanges(); } catch (Throwable ignored) {}
                }
                @Override public void setItem(int slot, @NotNull MenuItem item) {
                    if (slot < 0 || slot >= container.getContainerSize()) return;
                    container.setItem(slot, toStack(item));
                    try { if (sessions.get(p.getUUID()) == session && p.containerMenu instanceof PmlChestMenu) p.containerMenu.broadcastChanges(); } catch (Throwable ignored) {}
                }
                @Override public void clearItem(int slot) {
                    if (slot < 0 || slot >= container.getContainerSize()) return;
                    container.setItem(slot, ItemStack.EMPTY);
                    try { if (sessions.get(p.getUUID()) == session && p.containerMenu instanceof PmlChestMenu) p.containerMenu.broadcastChanges(); } catch (Throwable ignored) {}
                }
                @Override public void close() { FabricMenuService.this.close(player); }
                @Override public boolean isOpen() { return sessions.get(p.getUUID()) == session; }
            };
            ru.pml.api.gui.v1.SimplePagedMenuHandle handle = new ru.pml.api.gui.v1.SimplePagedMenuHandle(base, (periodTicks, task) -> {
                final ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
                    Thread t = new Thread(r, "pml-menu-refresh");
                    t.setDaemon(true);
                    return t;
                });
                final java.util.concurrent.atomic.AtomicBoolean running = new java.util.concurrent.atomic.AtomicBoolean(true);
                final Runnable tick = () -> {
                    if (!running.get() || sessions.get(p.getUUID()) != session) { running.set(false); exec.shutdownNow(); return; }
                    try {
                        net.minecraft.server.MinecraftServer srv = ((net.minecraft.server.level.ServerLevel) p.level()).getServer();
                        if (srv != null) srv.execute(() -> { if (running.get() && sessions.get(p.getUUID()) == session) { try { task.run(); } catch (Throwable ignored) {} } });
                    } catch (Throwable ignored) {}
                };
                exec.scheduleAtFixedRate(tick, Math.max(1, periodTicks) * 50L, Math.max(1, periodTicks) * 50L, TimeUnit.MILLISECONDS);
                return () -> { running.set(false); exec.shutdownNow(); };
            });
            session.handle = handle;
            if (m.onOpen() != null) {
                try { m.onOpen().accept(handle); } catch (Throwable ignored) {}
            }
            return Optional.<MenuHandle>of(handle);
        } catch (Throwable t) {
            cleanupSession(p.getUUID(), session);
            return Optional.empty();
        }
    }

    @Override
    public void close(@NotNull PlayerAudience player) {
        final ServerPlayer p = playerHandle(player);
        Session s = sessions.get(p.getUUID());
        cleanupSession(p.getUUID(), s, player);
        try { p.closeContainer(); } catch (Throwable ignored) {}
    }

    private void cleanupSession(UUID uuid, Session expected) {
        if (uuid == null) return;
        Session cur = sessions.get(uuid);
        if (expected != null && cur != expected) return;
        Session s = expected != null ? (sessions.remove(uuid, expected) ? expected : null) : sessions.remove(uuid);
        if (s == null || !s.closed.compareAndSet(false, true)) return;
        lastClicks.remove(uuid);
        lastClickNs.remove(uuid);
        ru.pml.api.gui.v1.SimplePagedMenuHandle h = s.handle;
        if (h != null) { try { h.stopRefresh(); } catch (Throwable ignored) {} }
        if (s.menu != null && s.menu.onClose() != null) {
            // onClose gets a best-effort audience; avoid leaking player handle here.
            // Callback contract is (PlayerAudience) in API; we don't have one here, so close() callers with audience should prefer handle.close().
        }
    }

    private void cleanupSession(UUID uuid, Session expected, PlayerAudience audience) {
        if (uuid == null) return;
        Session cur = sessions.get(uuid);
        if (expected != null && cur != expected) return;
        Session s = expected != null ? (sessions.remove(uuid, expected) ? expected : null) : sessions.remove(uuid);
        if (s == null || !s.closed.compareAndSet(false, true)) return;
        lastClicks.remove(uuid);
        lastClickNs.remove(uuid);
        ru.pml.api.gui.v1.SimplePagedMenuHandle h = s.handle;
        if (h != null) { try { h.stopRefresh(); } catch (Throwable ignored) {} }
        if (s.menu != null && s.menu.onClose() != null && audience != null) {
            try { s.menu.onClose().accept(audience); } catch (Throwable ignored) {}
        }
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
            Identifier id = Identifier.parse(item.id().toString());
            stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        } catch (Throwable t) {
            stack = new ItemStack(Items.PAPER);
        }
        if (stack.isEmpty()) stack = new ItemStack(Items.PAPER);
        stack.setCount(Math.max(1, Math.min(64, item.count())));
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
            @Override public UUID uniqueId() { return p.getUUID(); }
            @Override public String name() { return p.getGameProfile().name(); }
            @Override public Object handle() { return p; }
            @Override public void closeInventory() { try { p.closeContainer(); } catch (Throwable ignored) {} }
            @Override public @NotNull Optional<Position> position() {
                try {
                    net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) p.level();
                    ru.pml.api.base.Identifier world = ru.pml.api.base.Identifier.of(String.valueOf(level.dimension().identifier()));
                    return Optional.of(new Position(world, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
                } catch (Throwable t) { return Optional.empty(); }
            }
            @Override public @NotNull Optional<ru.pml.api.base.Identifier> worldName() {
                try {
                    net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) p.level();
                    return Optional.of(ru.pml.api.base.Identifier.of(String.valueOf(level.dimension().identifier())));
                } catch (Throwable t) { return Optional.empty(); }
            }
            @Override public boolean isOperator() {
                try {
                    MinecraftServer srv = ((ServerLevel) p.level()).getServer();
                    if (srv == null) return false;
                    return srv.getPlayerList().isOp(new NameAndId(p.getUUID(), p.getGameProfile().name()));
                } catch (Throwable t) { return false; }
            }
            @Override public void setOperator(boolean value) {
                try {
                    MinecraftServer srv = ((ServerLevel) p.level()).getServer();
                    if (srv == null) return;
                    net.minecraft.server.players.NameAndId id = new NameAndId(p.getUUID(), p.getGameProfile().name());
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
            MenuClick.ClickType ct = mapClick(input, button);
            MenuRules rules = menu.rules();
            boolean isTop = slot >= 0 && slot < menu.size();
            boolean shift = ct == MenuClick.ClickType.SHIFT_LEFT || ct == MenuClick.ClickType.SHIFT_RIGHT;

            if (isTop) {
                // Per-slot правила
                if ((!rules.allowedSlots().isEmpty() && !rules.allowedSlots().contains(Integer.valueOf(slot))) || !rules.slotPolicy().allow(slot, ct)) {
                    this.broadcastChanges();
                    return;
                }
                // Дедупликация дублей/тройных кликов (один физический клик может прийти несколькими событиями).
                String key = String.valueOf(slot);
                long now = System.nanoTime();
                String prev = lastClicks.get(viewer.getUUID());
                Long prevAt = lastClickNs.get(viewer.getUUID());
                if (key.equals(prev) && prevAt != null && (now - prevAt.longValue()) < 100_000_000L) {
                    this.broadcastChanges();
                    return;
                }
                lastClicks.put(viewer.getUUID(), key);
                lastClickNs.put(viewer.getUUID(), Long.valueOf(now));
                MenuItem item = menu.items().get(Integer.valueOf(slot));
                PlayerAudience audience = wrapPlayer(viewer);
                MenuClick click = new MenuClick() {
                    @Override public @NotNull PlayerAudience player() { return audience; }
                    @Override public int slot() { return slot; }
                    @Override public @NotNull ClickType type() { return ct; }
                    @Override public void close() { FabricMenuService.this.close(audience); }
                };
                try {
                    if (menu.globalClick() != null) menu.globalClick().accept(click);
                    if (item != null && item.onClick() != null) item.onClick().accept(click);
                } catch (Throwable ignored) {}
                // По умолчанию запрещаем перемещение предметов в GUI.
                if (!rules.allowItemMove() || (shift && !rules.allowShiftClick())) {
                    this.broadcastChanges();
                    return;
                }
                if (rules.allowItemMove()) {
                    super.clicked(slot, button, input, player);
                }
                this.broadcastChanges();
                return;
            }

            // Клик по инвентарю игрока при открытом меню.
            if (shift && (!rules.allowShiftClick() || !rules.allowItemMove())) {
                this.broadcastChanges();
                return;
            }
            if (!rules.allowPlayerInventoryClicks() && !rules.allowItemMove()) {
                // обычные клики по инвентарю игрока можно разрешать? по умолчанию безопасно разрешаем,
                // но перенос в GUI через shift уже заблокирован выше.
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
            Session s = sessions.get(viewer.getUUID());
            cleanupSession(viewer.getUUID(), s, wrapPlayer(viewer));
        }
    }
}
