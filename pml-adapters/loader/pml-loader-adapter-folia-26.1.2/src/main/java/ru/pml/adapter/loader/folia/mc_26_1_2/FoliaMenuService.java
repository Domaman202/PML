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
import org.bukkit.event.player.PlayerQuitEvent;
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
import ru.pml.api.gui.v1.SimplePagedMenuHandle;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.Position;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Folia-специфичная реализация меню. Использует GlobalRegionScheduler для планирования задач. */
class FoliaMenuService extends BukkitMenuService {
    FoliaMenuService(@NotNull Plugin plugin) {
        super(plugin);
    }

    @Override
    public @NotNull Optional<MenuHandle> openMenu(@NotNull PlayerAudience player, @NotNull Menu menu) {
        final Player p = playerHandle(player);
        final Menu m = menu;
        final FoliaMenuSession session = new FoliaMenuSession(m, null);
        MenuHandle base = new MenuHandle() {
            @Override public @NotNull PlayerAudience player() { return player; }
            @Override public void update() {
                Bukkit.getGlobalRegionScheduler().execute(plugin, () -> { p.updateInventory(); });
            }
            @Override public void setItem(int slot, @NotNull MenuItem item) {
                Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, toStack(item));
                    p.updateInventory();
                });
            }
            @Override public void clearItem(int slot) {
                Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, null);
                    p.updateInventory();
                });
            }
            @Override public void close() { FoliaMenuService.this.close(player); }
            @Override public boolean isOpen() { return sessions.containsKey(p.getUniqueId()); }
        };
        SimplePagedMenuHandle handle = new SimplePagedMenuHandle(base, (periodTicks, task) -> {
            final AtomicBoolean running = new AtomicBoolean(true);
            final Runnable[] ref = new Runnable[1];
            ref[0] = () -> {
                if (!running.get() || !base.isOpen()) return;
                task.run();
                Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                    if (running.get() && base.isOpen()) ref[0].run();
                }, Math.max(1L, periodTicks));
            };
            Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                if (running.get() && base.isOpen()) ref[0].run();
            }, Math.max(1L, periodTicks));
            return () -> running.set(false);
        });
        session.handle = handle;
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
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
            FoliaMenuSession real = new FoliaMenuSession(m, inv);
            real.handle = handle;
            sessions.put(p.getUniqueId(), real);
            p.openInventory(inv);
            if (m.onOpen() != null) {
                m.onOpen().accept(handle);
            }
        });
        return Optional.<MenuHandle>of(handle);
    }

    @Override
    public @NotNull CompletableFuture<Optional<MenuHandle>> openMenuAsync(@NotNull PlayerAudience player, @NotNull Menu menu) {
        final CompletableFuture<Optional<MenuHandle>> fut = new CompletableFuture<Optional<MenuHandle>>();
        final Player p = playerHandle(player);
        final Menu m = menu;
        final FoliaMenuSession session = new FoliaMenuSession(m, null);
        MenuHandle base = new MenuHandle() {
            @Override public @NotNull PlayerAudience player() { return player; }
            @Override public void update() { Bukkit.getGlobalRegionScheduler().execute(plugin, () -> { p.updateInventory(); }); }
            @Override public void setItem(int slot, @NotNull MenuItem item) {
                Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, toStack(item));
                    p.updateInventory();
                });
            }
            @Override public void clearItem(int slot) {
                Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
                    MenuSession s = sessions.get(p.getUniqueId());
                    if (s == null) return;
                    if (slot < 0 || slot >= s.inventory.getSize()) return;
                    s.inventory.setItem(slot, null);
                    p.updateInventory();
                });
            }
            @Override public void close() { FoliaMenuService.this.close(player); }
            @Override public boolean isOpen() { return sessions.containsKey(p.getUniqueId()); }
        };
        SimplePagedMenuHandle handle = new SimplePagedMenuHandle(base, (periodTicks, task) -> {
            final AtomicBoolean running = new AtomicBoolean(true);
            final Runnable[] ref = new Runnable[1];
            ref[0] = () -> {
                if (!running.get() || !base.isOpen()) return;
                task.run();
                Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                    if (running.get() && base.isOpen()) ref[0].run();
                }, Math.max(1L, periodTicks));
            };
            Bukkit.getGlobalRegionScheduler().runDelayed(plugin, (scheduledTask) -> {
                if (running.get() && base.isOpen()) ref[0].run();
            }, Math.max(1L, periodTicks));
            return () -> running.set(false);
        });
        session.handle = handle;
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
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
            FoliaMenuSession real = new FoliaMenuSession(m, inv);
            real.handle = handle;
            sessions.put(p.getUniqueId(), real);
            p.openInventory(inv);
            if (m.onOpen() != null) {
                m.onOpen().accept(handle);
            }
            fut.complete(Optional.<MenuHandle>of(handle));
        });
        return fut;
    }

    @Override
    public void close(@NotNull PlayerAudience player) {
        final Player p = playerHandle(player);
        MenuSession session = sessions.get(p.getUniqueId());
        cleanupSession(p.getUniqueId(), session, player);
        Bukkit.getGlobalRegionScheduler().execute(plugin, p::closeInventory);
    }

    @Override
    protected PlayerAudience wrapPlayer(final Player p) {
        return new PlayerAudience() {
            @Override public void sendMessage(String message) { p.sendMessage(message == null ? "" : message); }
            @Override public void sendMessage(Text message) { p.sendMessage(FoliaTexts.toAdventure(message == null ? Text.empty() : message)); }
            @Override public UUID uniqueId() { return p.getUniqueId(); }
            @Override public String name() { return p.getName(); }
            @Override public Object handle() { return p; }
            @Override public void closeInventory() { Bukkit.getGlobalRegionScheduler().execute(plugin, p::closeInventory); }
            @Override public boolean isOperator() { return p.isOp(); }
            @Override public void setOperator(boolean value) { Bukkit.getGlobalRegionScheduler().execute(plugin, () -> p.setOp(value)); }
            @Override public @NotNull Optional<Position> position() {
                Location l = p.getLocation();
                if (l == null || l.getWorld() == null) return Optional.empty();
                return Optional.of(new Position(Identifier.of(l.getWorld().getName()), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
            }
            @Override public @NotNull Optional<Identifier> worldName() {
                return p.getWorld() == null ? Optional.empty() : Optional.of(Identifier.of(p.getWorld().getName()));
            }
            @Override public boolean teleport(@NotNull Position position) {
                if (position == null) return false;
                World w = Bukkit.getWorld(position.world().toString());
                if (w == null) w = Bukkit.getWorld(position.world().path());
                if (w == null) return false;
                Location loc = new Location(w, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
                p.teleportAsync(loc);
                return true;
            }
        };
    }

    static class FoliaMenuSession extends MenuSession {
        FoliaMenuSession(Menu menu, Inventory inventory) { super(menu, inventory); }
    }
}