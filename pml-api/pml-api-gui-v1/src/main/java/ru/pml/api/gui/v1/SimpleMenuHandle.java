package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Портируемый fallback-хэндл меню: обновление через переоткрытие меню.
 */
final class SimpleMenuHandle implements MenuHandle {
    private final PlayerAudience player;
    private final MenuService service;
    private volatile Text title;
    private volatile int rows;
    private volatile MenuRules rules;
    private volatile Consumer<MenuClick> globalClick;
    private final Map<Integer, MenuItem> items = new LinkedHashMap<Integer, MenuItem>();
    private volatile boolean open = true;

    SimpleMenuHandle(PlayerAudience player, Menu menu, MenuService service) {
        this.player = Objects.requireNonNull(player, "player");
        this.service = Objects.requireNonNull(service, "service");
        this.title = menu.title();
        this.rows = menu.rows();
        this.rules = menu.rules();
        this.globalClick = menu.globalClick();
        this.items.putAll(menu.items());
    }

    @Override public @NotNull PlayerAudience player() { return player; }

    @Override
    public synchronized void update() {
        if (!open) return;
        Menu.Builder b = Menu.builder().title(title).rows(rows).rules(rules).onClick(globalClick);
        for (MenuItem it : items.values()) b.item(it);
        service.open(player, b.build());
    }

    @Override
    public synchronized void setItem(int slot, @NotNull MenuItem item) {
        Objects.requireNonNull(item, "item");
        items.put(slot, item.slot() == slot ? item : MenuItem.builder(slot).item(item.itemId()).name(item.name()).lore(item.lore()).amount(item.amount()).onClick(item.onClick()).build());
        update();
    }

    @Override
    public synchronized void clearItem(int slot) {
        items.remove(slot);
        update();
    }

    @Override
    public synchronized void close() {
        open = false;
        service.close(player);
    }

    @Override public boolean isOpen() { return open; }
}
