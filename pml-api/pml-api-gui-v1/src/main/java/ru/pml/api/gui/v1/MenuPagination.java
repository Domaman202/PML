package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Простой помощник пагинации меню.
 */
public final class MenuPagination {
    private MenuPagination() {}

    public static <T> @NotNull Menu page(@NotNull Text title, int rows,
                                         @NotNull List<T> items, int page, int pageSize,
                                         @NotNull Function<T, MenuItem> renderer,
                                         int prevSlot, int nextSlot,
                                         @NotNull MenuItem prevButton,
                                         @NotNull MenuItem nextButton,
                                         @NotNull Consumer<Integer> openPage) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(renderer, "renderer");
        Objects.requireNonNull(openPage, "openPage");
        if (rows < 2 || rows > 6) rows = 6;
        int safePageSize = Math.max(1, pageSize);
        int totalPages = Math.max(1, (items.size() + safePageSize - 1) / safePageSize);
        int p = Math.max(0, Math.min(page, totalPages - 1));
        Menu.Builder b = Menu.builder().title(title).rows(rows).rules(MenuRules.denyAll());
        int from = p * safePageSize;
        int to = Math.min(items.size(), from + safePageSize);
        List<T> slice = new ArrayList<T>(items.subList(from, to));
        for (T it : slice) {
            MenuItem rendered = renderer.apply(it);
            if (rendered != null) b.item(rendered);
        }
        if (p > 0) {
            final int prev = p - 1;
            b.item(MenuItem.builder(prevSlot).item(prevButton.itemId()).name(prevButton.name()).lore(prevButton.lore()).amount(prevButton.amount()).onClick(c -> openPage.accept(prev)).build());
        }
        if (p + 1 < totalPages) {
            final int next = p + 1;
            b.item(MenuItem.builder(nextSlot).item(nextButton.itemId()).name(nextButton.name()).lore(nextButton.lore()).amount(nextButton.amount()).onClick(c -> openPage.accept(next)).build());
        }
        return b.build();
    }
}
