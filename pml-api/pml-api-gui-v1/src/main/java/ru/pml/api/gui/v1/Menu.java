package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable menu definition.
 */
@Stable
public final class Menu {
    private final Text title;
    private final int rows;
    private final Map<Integer, MenuItem> items;

    private Menu(Builder b) {
        this.title = b.title == null ? Text.empty() : b.title;
        this.rows = b.rows;
        this.items = Collections.unmodifiableMap(new LinkedHashMap<Integer, MenuItem>(b.items));
    }

    public static @NotNull Builder builder() { return new Builder(); }

    public @NotNull Text title() { return title; }
    public int rows() { return rows; }
    public int size() { return rows * 9; }
    public @NotNull Map<Integer, MenuItem> items() { return items; }

    public static final class Builder {
        private Text title = Text.empty();
        private int rows = 3;
        private final Map<Integer, MenuItem> items = new LinkedHashMap<Integer, MenuItem>();

        public @NotNull Builder title(@NotNull Text title) {
            this.title = Objects.requireNonNull(title, "title");
            return this;
        }

        public @NotNull Builder rows(int rows) {
            if (rows < 1 || rows > 6) throw new IllegalArgumentException("rows must be 1..6");
            this.rows = rows;
            return this;
        }

        public @NotNull Builder item(@NotNull MenuItem item) {
            Objects.requireNonNull(item, "item");
            this.items.put(Integer.valueOf(item.slot()), item);
            return this;
        }

        public @NotNull Menu build() { return new Menu(this); }
    }
}
