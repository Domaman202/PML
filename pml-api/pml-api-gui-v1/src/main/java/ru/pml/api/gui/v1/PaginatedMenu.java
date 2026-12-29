package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Готовый компонент пагинации меню.
 */
public final class PaginatedMenu<T> {
    private final Text title;
    private final int rows;
    private final List<T> entries = new ArrayList<T>();
    private final Function<T, MenuItem> renderer;
    private final MenuRules rules;
    private int page;
    private int previousSlot = -1;
    private int nextSlot = -1;
    private MenuItem previousItem;
    private MenuItem nextItem;

    public PaginatedMenu(@NotNull Text title, int rows, @NotNull Function<T, MenuItem> renderer) {
        this.title = Objects.requireNonNull(title, "title");
        this.rows = Math.max(2, Math.min(6, rows));
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.rules = MenuRules.denyAll();
    }

    public @NotNull PaginatedMenu<T> entries(@NotNull List<T> entries) {
        this.entries.clear();
        if (entries != null) this.entries.addAll(entries);
        return this;
    }

    public @NotNull PaginatedMenu<T> nav(int previousSlot, @NotNull MenuItem previousItem, int nextSlot, @NotNull MenuItem nextItem) {
        this.previousSlot = previousSlot;
        this.previousItem = previousItem;
        this.nextSlot = nextSlot;
        this.nextItem = nextItem;
        return this;
    }

    public int page() { return page; }
    public @NotNull PaginatedMenu<T> page(int page) { this.page = Math.max(0, page); return this; }

    public int totalPages(int pageSize) {
        int ps = Math.max(1, pageSize);
        return Math.max(1, (entries.size() + ps - 1) / ps);
    }

    public @NotNull Menu build(int pageSize) {
        int ps = Math.max(1, pageSize);
        int total = totalPages(ps);
        int p = Math.max(0, Math.min(page, total - 1));
        this.page = p;
        Menu.Builder b = Menu.builder().title(title).rows(rows).rules(rules);
        int from = p * ps;
        int to = Math.min(entries.size(), from + ps);
        for (int i = from; i < to; i++) {
            MenuItem item = renderer.apply(entries.get(i));
            if (item != null) b.item(item);
        }
        if (p > 0 && previousItem != null && previousSlot >= 0) {
            final int prev = p - 1;
            b.item(MenuItem.builder(previousSlot).item(previousItem.itemId()).name(previousItem.name()).lore(previousItem.lore()).amount(previousItem.amount())
                    .onClick(c -> { this.page = prev; }).build());
        }
        if (p + 1 < total && nextItem != null && nextSlot >= 0) {
            final int next = p + 1;
            b.item(MenuItem.builder(nextSlot).item(nextItem.itemId()).name(nextItem.name()).lore(nextItem.lore()).amount(nextItem.amount())
                    .onClick(c -> { this.page = next; }).build());
        }
        return b.build();
    }

    /** Открывает текущую страницу и переоткрывает при навигации. */
    public void open(@NotNull MenuService service, @NotNull PlayerAudience player, int pageSize) {
        Menu menu = build(pageSize);
        // Оборачиваем навигацию: пересобираем с обработчиками
        final int ps = Math.max(1, pageSize);
        service.openMenu(player, buildWithNavigation(service, player, ps));
    }

    private @NotNull Menu buildWithNavigation(@NotNull MenuService service, @NotNull PlayerAudience player, int pageSize) {
        int total = totalPages(pageSize);
        int p = Math.max(0, Math.min(page, total - 1));
        this.page = p;
        Menu.Builder b = Menu.builder().title(title).rows(rows).rules(rules);
        int from = p * pageSize;
        int to = Math.min(entries.size(), from + pageSize);
        for (int i = from; i < to; i++) {
            MenuItem item = renderer.apply(entries.get(i));
            if (item != null) b.item(item);
        }
        if (p > 0 && previousItem != null && previousSlot >= 0) {
            final int prev = p - 1;
            b.item(MenuItem.builder(previousSlot).item(previousItem.itemId()).name(previousItem.name()).lore(previousItem.lore()).amount(previousItem.amount())
                    .onClick(c -> { this.page = prev; open(service, player, pageSize); }).build());
        }
        if (p + 1 < total && nextItem != null && nextSlot >= 0) {
            final int next = p + 1;
            b.item(MenuItem.builder(nextSlot).item(nextItem.itemId()).name(nextItem.name()).lore(nextItem.lore()).amount(nextItem.amount())
                    .onClick(c -> { this.page = next; open(service, player, pageSize); }).build());
        }
        return b.build();
    }
}
