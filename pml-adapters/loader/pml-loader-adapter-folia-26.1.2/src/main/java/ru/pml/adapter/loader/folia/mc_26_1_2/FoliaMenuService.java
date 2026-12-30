package ru.pml.adapter.loader.folia.mc_26_1_2;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Identifier;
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

/**
 * Folia/Paper реализация {@link MenuService} на базе Bukkit inventory.
 */
final class FoliaMenuService implements MenuService, Listener {
    private final Plugin plugin;
    private final Map<UUID, MenuSession> sessions = new ConcurrentHashMap<UUID, MenuSession>();
    private final Map<UUID, String> lastClicks = new ConcurrentHashMap<UUID, String>();
    private final Map<UUID, Long> lastClickNs = new ConcurrentHashMap<UUID, Long>();

    FoliaMenuService(@NotNull Plugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public boolean open(@NotNull PlayerAudience player, @NotNull Menu menu) {
        return openMenu(player, menu).isPresent();
    }

    @Override
    public @NotNull Optional<MenuHandle> openMenu(@NotNull PlayerAudience player, @NotNull Menu menu) {
        final Player p = playerHandle(player);
        final Menu m = menu;
        final MenuSession session = new MenuSession(m, null);
        MenuHandle base = new MenuHandle() {
            @Override public @NotNull PlayerAudience player() { return player; }
            @Override public void update() {
                FoliaCompat.runOnPlayer(plugin, p, () -> { try { p.updateInventory(); } catch (Throwable ignored) {} });
            }
            @Override public void setItem(int slot, @NotNull MenuItem item) {
                FoliaCompat.runOnPlayer(plugin, p, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, toStack(item));
                    try { p.updateInventory(); } catch (Throwable ignored) {}
                });
            }
            @Override public void clearItem(int slot) {
                FoliaCompat.runOnPlayer(plugin, p, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, null);
                    try { p.updateInventory(); } catch (Throwable ignored) {}
                });
            }
            @Override public void close() { FoliaMenuService.this.close(player); }
            @Override public boolean isOpen() { return sessions.containsKey(p.getUniqueId()); }
        };
        ru.pml.api.gui.v1.SimplePagedMenuHandle handle = new ru.pml.api.gui.v1.SimplePagedMenuHandle(base, (periodTicks, task) -> {
            final java.util.concurrent.atomic.AtomicBoolean running = new java.util.concurrent.atomic.AtomicBoolean(true);
            final Runnable[] ref = new Runnable[1];
            ref[0] = () -> {
                if (!running.get() || !base.isOpen()) return;
                try { task.run(); } catch (Throwable ignored) {}
                try {
                    Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                        if (running.get() && base.isOpen()) ref[0].run();
                    }, Math.max(1L, periodTicks));
                } catch (Throwable t) {
                    // fallback: no-op (non-Folia runtime)
                }
            };
            try {
                Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                    if (running.get() && base.isOpen()) ref[0].run();
                }, Math.max(1L, periodTicks));
            } catch (Throwable ignored) {}
            return () -> running.set(false);
        });
        session.handle = handle;
        FoliaCompat.runOnPlayer(plugin, p, () -> {
            try {
                Inventory inv = Bukkit.createInventory(p, m.size(), FoliaTexts.toAdventure(m.title()));
                for (MenuItem item : m.items().values()) {
                    if (item.slot() < 0 || item.slot() >= inv.getSize()) continue;
                    inv.setItem(item.slot(), toStack(item));
                }
                if (m.filler() != null) {
                    for (int i = 0; i < inv.getSize(); i++) {
                        if (inv.getItem(i) == null) inv.setItem(i, toStack(m.filler()));
                    }
                }
                MenuSession real = new MenuSession(m, inv);
                real.handle = handle;
                sessions.put(p.getUniqueId(), real);
                p.openInventory(inv);
                if (m.onOpen() != null) {
                    try { m.onOpen().accept(handle); } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                cleanupSession(p.getUniqueId(), session, player);
                cleanupSession(p.getUniqueId(), sessions.get(p.getUniqueId()), player);
            }
        });
        return Optional.<MenuHandle>of(handle);
    }

    @Override
    public @NotNull java.util.concurrent.CompletableFuture<Optional<MenuHandle>> openMenuAsync(@NotNull PlayerAudience player, @NotNull Menu menu) {
        final java.util.concurrent.CompletableFuture<Optional<MenuHandle>> fut = new java.util.concurrent.CompletableFuture<Optional<MenuHandle>>();
        final Player p = playerHandle(player);
        final Menu m = menu;
        final MenuSession session = new MenuSession(m, null);
        MenuHandle base = new MenuHandle() {
            @Override public @NotNull PlayerAudience player() { return player; }
            @Override public void update() { FoliaCompat.runOnPlayer(plugin, p, () -> { try { p.updateInventory(); } catch (Throwable ignored) {} }); }
            @Override public void setItem(int slot, @NotNull MenuItem item) {
                FoliaCompat.runOnPlayer(plugin, p, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, toStack(item));
                    try { p.updateInventory(); } catch (Throwable ignored) {}
                });
            }
            @Override public void clearItem(int slot) {
                FoliaCompat.runOnPlayer(plugin, p, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, null);
                    try { p.updateInventory(); } catch (Throwable ignored) {}
                });
            }
            @Override public void close() { FoliaMenuService.this.close(player); }
            @Override public boolean isOpen() { return sessions.containsKey(p.getUniqueId()); }
        };
        ru.pml.api.gui.v1.SimplePagedMenuHandle handle = new ru.pml.api.gui.v1.SimplePagedMenuHandle(base, (periodTicks, task) -> {
            final java.util.concurrent.atomic.AtomicBoolean running = new java.util.concurrent.atomic.AtomicBoolean(true);
            final Runnable[] ref = new Runnable[1];
            ref[0] = () -> {
                if (!running.get() || !base.isOpen()) return;
                try { task.run(); } catch (Throwable ignored) {}
                try {
                    Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                        if (running.get() && base.isOpen()) ref[0].run();
                    }, Math.max(1L, periodTicks));
                } catch (Throwable t) { }
            };
            try {
                Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                    if (running.get() && base.isOpen()) ref[0].run();
                }, Math.max(1L, periodTicks));
            } catch (Throwable ignored) {}
            return () -> running.set(false);
        });
        session.handle = handle;
        FoliaCompat.runOnPlayer(plugin, p, () -> {
            try {
                Inventory inv = Bukkit.createInventory(p, m.size(), FoliaTexts.toAdventure(m.title()));
                for (MenuItem item : m.items().values()) {
                    if (item.slot() < 0 || item.slot() >= inv.getSize()) continue;
                    inv.setItem(item.slot(), toStack(item));
                }
                if (m.filler() != null) {
                    for (int i = 0; i < inv.getSize(); i++) {
                        if (inv.getItem(i) == null) inv.setItem(i, toStack(m.filler()));
                    }
                }
                MenuSession real = new MenuSession(m, inv);
                real.handle = handle;
                sessions.put(p.getUniqueId(), real);
                p.openInventory(inv);
                if (m.onOpen() != null) {
                    try { m.onOpen().accept(handle); } catch (Throwable ignored) {}
                }
                fut.complete(Optional.<MenuHandle>of(handle));
            } catch (Throwable t) {
                cleanupSession(p.getUniqueId(), sessions.get(p.getUniqueId()), player);
                fut.complete(Optional.<MenuHandle>empty());
            }
        });
        return fut;
    }

    @Override
    public void close(@NotNull PlayerAudience player) {
        final Player p = playerHandle(player);
        MenuSession session = sessions.get(p.getUniqueId());
        cleanupSession(p.getUniqueId(), session, player);
        FoliaCompat.runOnPlayer(plugin, p, p::closeInventory);
    }

    private void cleanupSession(UUID uuid, MenuSession expected, PlayerAudience audience) {
        if (uuid == null) return;
        MenuSession cur = sessions.get(uuid);
        if (expected != null && cur != expected) return;
        MenuSession s = expected != null ? (sessions.remove(uuid, expected) ? expected : null) : sessions.remove(uuid);
        if (s == null || !s.closed.compareAndSet(false, true)) return;
        lastClicks.remove(uuid);
        lastClickNs.remove(uuid);
        ru.pml.api.gui.v1.SimplePagedMenuHandle h = s.handle;
        if (h != null) { try { h.stopRefresh(); } catch (Throwable ignored) {} }
        if (s.menu != null && s.menu.onClose() != null && audience != null) {
            try { s.menu.onClose().accept(audience); } catch (Throwable ignored) {}
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player p = (Player) event.getWhoClicked();
        MenuSession session = sessions.get(p.getUniqueId());
        if (session == null) return;
        if (event.getView().getTopInventory() != session.inventory) return;

        int raw = event.getRawSlot();
        int topSize = session.inventory.getSize();
        MenuClick.ClickType type = mapClick(event);
        boolean isTop = raw >= 0 && raw < topSize;
        MenuRules rules = session.menu.rules();

        // Правила переноса/shift-click.
        // Точная политика drag/shift/number-key/collect.
        InventoryAction action = event.getAction();
        if (action == InventoryAction.HOTBAR_SWAP || action == InventoryAction.HOTBAR_MOVE_AND_READD) {
            if (isTop || !rules.allowPlayerInventoryClicks() || !rules.allowItemMove() || !rules.allowShiftClick()) event.setCancelled(true);
        }
        if (action == InventoryAction.COLLECT_TO_CURSOR && (!rules.allowItemMove() || !rules.allowPlayerInventoryClicks())) {
            event.setCancelled(true);
        }
        if (isTop) {
            if (!rules.allowItemMove()) event.setCancelled(true);
            if (isShift(type) && (!rules.allowShiftClick() || !rules.allowItemMove())) event.setCancelled(true);
        } else {
            // Клик по инвентарю игрока при открытом меню.
            if (!rules.allowPlayerInventoryClicks()) {
                if (isShift(type) || action == InventoryAction.MOVE_TO_OTHER_INVENTORY || action == InventoryAction.COLLECT_TO_CURSOR) {
                    event.setCancelled(true);
                }
            } else if (isShift(type) && (!rules.allowShiftClick() || !rules.allowItemMove())) {
                event.setCancelled(true);
            }
        }
        // По умолчанию меню не даёт забирать предметы из GUI.
        if (isTop && !rules.allowItemMove()) event.setCancelled(true);

        if (!isTop) return;
        // Per-slot правила
        if ((!rules.allowedSlots().isEmpty() && !rules.allowedSlots().contains(Integer.valueOf(raw))) || !rules.slotPolicy().allow(raw, type)) {
            return;
        }
        // Дедупликация дублей/тройных кликов (в т.ч. double-click события).
        String key = String.valueOf(raw);
        long now = System.nanoTime();
        String prev = lastClicks.get(p.getUniqueId());
        Long prevAt = lastClickNs.get(p.getUniqueId());
        if (key.equals(prev) && prevAt != null && (now - prevAt.longValue()) < 100_000_000L) {
            return;
        }
        lastClicks.put(p.getUniqueId(), key);
        lastClickNs.put(p.getUniqueId(), Long.valueOf(now));

        MenuItem item = session.menu.items().get(Integer.valueOf(raw));
        PlayerAudience audience = wrapPlayer(p);
        MenuClick click = new MenuClick() {
            @Override public @NotNull PlayerAudience player() { return audience; }
            @Override public int slot() { return raw; }
            @Override public @NotNull ClickType type() { return type; }
            @Override public void close() { FoliaMenuService.this.close(audience); }
        };
        try {
            if (session.menu.globalClick() != null) session.menu.globalClick().accept(click);
            if (item != null && item.onClick() != null) item.onClick().accept(click);
        } catch (Throwable t) {
            p.sendMessage("§c[PML] Ошибка действия меню: " + t.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player p = (Player) event.getWhoClicked();
        MenuSession session = sessions.get(p.getUniqueId());
        if (session == null) return;
        if (event.getView().getTopInventory() != session.inventory) return;
        MenuRules rules = session.menu.rules();
        for (int slot : event.getRawSlots()) {
            if (slot >= 0 && slot < session.inventory.getSize()) {
                if (!rules.allowDrag() || !rules.allowItemMove()) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        Player p = (Player) event.getPlayer();
        MenuSession session = sessions.get(p.getUniqueId());
        if (session != null && event.getInventory() == session.inventory) {
            cleanupSession(p.getUniqueId(), session, wrapPlayer(p));
        }
    }

    private static ItemStack toStack(MenuItem item) {
        Material mat = Material.matchMaterial(item.id().toString());
        if (mat == null) mat = Material.matchMaterial("minecraft:" + item.id().toString());
        if (mat == null) mat = Material.PAPER;
        ItemStack stack = new ItemStack(mat, Math.max(1, item.count()));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            try {
                meta.displayName(FoliaTexts.toAdventure(item.name()));
            } catch (Throwable t) {
                meta.setDisplayName(item.name().toPlain());
            }
            if (!item.lore().isEmpty()) {
                try {
                    List<Component> lore = new ArrayList<Component>();
                    for (Text line : item.lore()) lore.add(FoliaTexts.toAdventure(line == null ? Text.empty() : line));
                    meta.lore(lore);
                } catch (Throwable t) {
                    List<String> lore = new ArrayList<String>();
                    for (Text line : item.lore()) lore.add(line == null ? "" : line.toPlain());
                    meta.setLore(lore);
                }
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static boolean isShift(MenuClick.ClickType t) {
        return t == MenuClick.ClickType.SHIFT_LEFT || t == MenuClick.ClickType.SHIFT_RIGHT;
    }

    private static MenuClick.ClickType mapClick(InventoryClickEvent e) {
        switch (e.getClick()) {
            case LEFT: return MenuClick.ClickType.LEFT;
            case RIGHT: return MenuClick.ClickType.RIGHT;
            case SHIFT_LEFT: return MenuClick.ClickType.SHIFT_LEFT;
            case SHIFT_RIGHT: return MenuClick.ClickType.SHIFT_RIGHT;
            case MIDDLE: return MenuClick.ClickType.MIDDLE;
            case DROP:
            case CONTROL_DROP: return MenuClick.ClickType.DROP;
            case NUMBER_KEY: return MenuClick.ClickType.NUMBER_KEY;
            default: return MenuClick.ClickType.OTHER;
        }
    }

    private static Player playerHandle(PlayerAudience player) {
        Object h = player.handle();
        if (h instanceof Player) return (Player) h;
        throw new IllegalArgumentException("Folia PlayerAudience handle is not a Bukkit Player");
    }

    private PlayerAudience wrapPlayer(final Player p) {
        return new PlayerAudience() {
            @Override public void sendMessage(String message) { p.sendMessage(message == null ? "" : message); }
            @Override public void sendMessage(Text message) { p.sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); }
            @Override public UUID uniqueId() { return p.getUniqueId(); }
            @Override public String name() { return p.getName(); }
            @Override public Object handle() { return p; }
            @Override public void closeInventory() { FoliaCompat.runOnPlayer(plugin, p, p::closeInventory); }
            @Override public boolean isOperator() { try { return p.isOp(); } catch (Throwable t) { return false; } }
            @Override public void setOperator(boolean value) { FoliaCompat.runOnPlayer(plugin, p, () -> { try { p.setOp(value); } catch (Throwable ignored) {} }); }
            @Override public @NotNull Optional<Position> position() {
                try {
                    Location l = p.getLocation();
                    if (l == null || l.getWorld() == null) return Optional.empty();
                    return Optional.of(new Position(Identifier.of(l.getWorld().getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
                } catch (Throwable t) { return Optional.empty(); }
            }
            @Override public @NotNull Optional<Identifier> worldName() {
                try { return p.getWorld() == null ? Optional.empty() : Optional.of(Identifier.of(p.getWorld().getName())); }
                catch (Throwable t) { return Optional.empty(); }
            }
            @Override public boolean teleport(@NotNull Position position) {
                try {
                    if (position == null) return false;
                    World w = Bukkit.getWorld(position.world().toString());
                    if (w == null) w = Bukkit.getWorld(position.world().path());
                    if (w == null) return false;
                    Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
                    try { p.teleportAsync(loc); return true; } catch (Throwable noAsync) { p.teleport(loc); return true; }
                } catch (Throwable t) { return false; }
            }
        };
    }

    private static final class MenuSession {
        final Menu menu;
        final Inventory inventory;
        final java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean(false);
        volatile ru.pml.api.gui.v1.SimplePagedMenuHandle handle;
        MenuSession(Menu menu, Inventory inventory) { this.menu = menu; this.inventory = inventory; }
    }
}
