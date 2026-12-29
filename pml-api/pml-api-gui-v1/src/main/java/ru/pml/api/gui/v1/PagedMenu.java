package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Пагинированное меню с состоянием страницы внутри MenuHandle.
 */
public final class PagedMenu<T> {
    private final Text title;
    private final int rows;
    private final List<T> entries = new ArrayList<T>();
    private final Function<T, MenuItem> renderer;
    private MenuRules rules;
    private int previousSlot = -1;
    private int nextSlot = -1;
    private MenuItem previousItem;
    private MenuItem nextItem;
    private MenuItem filler;
    private java.util.function.Consumer<PlayerAudience> onClose;
    private java.util.function.Consumer<MenuHandle> onOpen;

    public PagedMenu(@NotNull Text title, int rows, @NotNull Function<T, MenuItem> renderer) {
        this.title = Objects.requireNonNull(title, "title");
        this.rows = Math.max(2, Math.min(6, rows));
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.rules = MenuRules.denyAll();
    }

    public @NotNull PagedMenu<T> entries(@NotNull List<T> entries) { this.entries.clear(); if (entries != null) this.entries.addAll(entries); return this; }
    public @NotNull PagedMenu<T> filler(@NotNull MenuItem filler) { this.filler = filler; return this; }
    public @NotNull PagedMenu<T> rules(@NotNull MenuRules rules) { this.rules = Objects.requireNonNull(rules, "rules"); return this; }
    public @NotNull PagedMenu<T> onClose(java.util.function.Consumer<PlayerAudience> onClose) { this.onClose = onClose; return this; }
    public @NotNull PagedMenu<T> onOpen(java.util.function.Consumer<MenuHandle> onOpen) { this.onOpen = onOpen; return this; }
    public @NotNull PagedMenu<T> nav(int previousSlot, @NotNull MenuItem previousItem, int nextSlot, @NotNull MenuItem nextItem) {
        this.previousSlot = previousSlot; this.previousItem = previousItem; this.nextSlot = nextSlot; this.nextItem = nextItem; return this;
    }

    public int totalPages(int pageSize) { int ps = Math.max(1, pageSize); return Math.max(1, (entries.size() + ps - 1) / ps); }

    public @NotNull Optional<PagedMenuHandle> open(@NotNull MenuService service, @NotNull PlayerAudience player, int pageSize) {
        final int ps = Math.max(1, pageSize);
        Menu menu = build(0, ps);
        Optional<MenuHandle> opened = service.openMenu(player, menu);
        if (!opened.isPresent()) return Optional.empty();
        MenuHandle base = opened.get();
        final SimplePagedMenuHandle handle = (base instanceof SimplePagedMenuHandle)
                ? (SimplePagedMenuHandle) base
                : new SimplePagedMenuHandle(base);
        handle.setTotalPages(totalPages(ps));
        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            int total = totalPages(ps);
            int p = Math.max(0, Math.min(handle.page(), total - 1));
            if (p != handle.page()) handle.page(p);
            int size = rows * 9;
            // fill all with filler/clear
            for (int i = 0; i < size; i++) {
                if (filler != null) handle.setItem(i, copyItem(i, filler, null));
                else handle.clearItem(i);
            }
            int from = p * ps;
            int to = Math.min(entries.size(), from + ps);
            int slot = 0;
            for (int i = from; i < to && slot < size; i++) {
                MenuItem it = renderer.apply(entries.get(i));
                if (it == null) continue;
                while (slot == previousSlot || slot == nextSlot) slot++;
                if (slot >= size) break;
                handle.setItem(slot, copyItem(slot, it, it.onClick()));
                slot++;
            }
            if (p > 0 && previousItem != null && previousSlot >= 0) {
                handle.setItem(previousSlot, copyItem(previousSlot, previousItem, c -> { handle.page(handle.page() - 1); render[0].run(); }));
            }
            if (p + 1 < total && nextItem != null && nextSlot >= 0) {
                handle.setItem(nextSlot, copyItem(nextSlot, nextItem, c -> { handle.page(handle.page() + 1); render[0].run(); }));
            }
            handle.update();
        };
        handle.setRefresher(render[0]);
        render[0].run();
        return Optional.<PagedMenuHandle>of(handle);
    }

    private @NotNull Menu build(int page, int pageSize) {
        int total = totalPages(pageSize);
        int p = Math.max(0, Math.min(page, total - 1));
        Menu.Builder b = Menu.builder().title(title).rows(rows).rules(rules);
        if (filler != null) b.filler(filler);
        if (onClose != null) b.onClose(onClose);
        if (onOpen != null) b.onOpen(onOpen);
        int from = p * pageSize;
        int to = Math.min(entries.size(), from + pageSize);
        int slot = 0;
        for (int i = from; i < to && slot < rows * 9; i++) {
            MenuItem it = renderer.apply(entries.get(i));
            if (it == null) continue;
            while (slot == previousSlot || slot == nextSlot) slot++;
            if (slot >= rows * 9) break;
            b.item(copyItem(slot, it, it.onClick()));
            slot++;
        }
        if (p > 0 && previousItem != null && previousSlot >= 0) b.item(copyItem(previousSlot, previousItem, null));
        if (p + 1 < total && nextItem != null && nextSlot >= 0) b.item(copyItem(nextSlot, nextItem, null));
        return b.build();
    }

    private static @NotNull MenuItem copyItem(int slot, @NotNull MenuItem src, java.util.function.Consumer<MenuClick> onClick) {
        MenuItem.Builder b = MenuItem.builder(slot)
                .item(src.itemId())
                .name(src.name())
                .lore(src.lore())
                .amount(src.amount());
        if (onClick != null) b.onClick(onClick);
        return b.build();
    }
}
