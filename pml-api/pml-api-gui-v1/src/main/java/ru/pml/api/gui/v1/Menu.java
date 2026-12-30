package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import ru.pml.api.server.v1.PlayerAudience;

/**
 * Неизменяемое описание меню.
 */
@Stable
public final class Menu {
    private final Text title;
    private final int rows;
    private final Map<Integer, MenuItem> items;
    private final MenuRules rules;
    private final Consumer<MenuClick> globalClick;
    private final Consumer<MenuHandle> onOpen;
    private final Consumer<PlayerAudience> onClose;
    private final MenuItem filler;

    private Menu(Builder b) {
        this.title = b.title == null ? Text.empty() : b.title;
        this.rows = b.rows;
        this.items = Collections.unmodifiableMap(new LinkedHashMap<Integer, MenuItem>(b.items));
        this.rules = b.rules == null ? MenuRules.denyAll() : b.rules;
        this.globalClick = b.globalClick;
        this.onOpen = b.onOpen;
        this.onClose = b.onClose;
        this.filler = b.filler;
    }

    public static @NotNull Builder builder() { return new Builder(); }

    public @NotNull Text title() { return title; }
    public int rows() { return rows; }
    public int size() { return rows * 9; }
    public @NotNull Map<Integer, MenuItem> items() { return items; }
    public @NotNull MenuRules rules() { return rules; }
    /** Глобальный обработчик кликов (вызывается для кликов по меню). */
    public @Nullable Consumer<MenuClick> globalClick() { return globalClick; }
    /** Вызывается после фактического открытия меню (источник истины открытия). */
    public @Nullable Consumer<MenuHandle> onOpen() { return onOpen; }
    /** Вызывается при закрытии меню (игроком или программно), один раз на сессию. */
    public @Nullable Consumer<PlayerAudience> onClose() { return onClose; }
    /** Заполнитель readonly-слотов (опционально). */
    public @Nullable MenuItem filler() { return filler; }

    public static final class Builder {
        private Text title = Text.empty();
        private int rows = 3;
        private final Map<Integer, MenuItem> items = new LinkedHashMap<Integer, MenuItem>();
        private MenuRules rules = MenuRules.denyAll();
        private Consumer<MenuClick> globalClick;
        private Consumer<MenuHandle> onOpen;
        private Consumer<PlayerAudience> onClose;
        private MenuItem filler;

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

        public @NotNull Builder item(int slot, @NotNull ru.pml.api.inventory.v1.ItemStack item) {
            return item(MenuItem.of(slot, item));
        }

        public @NotNull Builder item(int slot, @NotNull ru.pml.api.inventory.v1.ItemStack item, @Nullable Consumer<MenuClick> onClick) {
            return item(MenuItem.of(slot, item, onClick));
        }

        /** Удобный alias для кнопки (item + click). */
        public @NotNull Builder button(int slot, @NotNull ru.pml.api.inventory.v1.ItemStack item, @Nullable Consumer<MenuClick> onClick) {
            return item(slot, item, onClick);
        }

        /** Кнопка из MenuItem (slot берётся из item). */
        public @NotNull Builder button(@NotNull MenuItem item) {
            return item(item);
        }

        /** Правила переносов/shift-click/drag. */
        public @NotNull Builder rules(@NotNull MenuRules rules) {
            this.rules = Objects.requireNonNull(rules, "rules");
            return this;
        }

        /** Глобальный обработчик кликов по слотам меню. */
        public @NotNull Builder onClick(@Nullable Consumer<MenuClick> globalClick) {
            this.globalClick = globalClick;
            return this;
        }

        /** Callback фактического открытия меню (может быть вызван асинхронно относительно openMenu()). */
        public @NotNull Builder onOpen(@Nullable Consumer<MenuHandle> onOpen) { this.onOpen = onOpen; return this; }
        /** Callback закрытия меню (один раз; источник истины закрытия). */
        public @NotNull Builder onClose(@Nullable Consumer<PlayerAudience> onClose) { this.onClose = onClose; return this; }
        /** Установить readonly filler для пустых слотов. */
        public @NotNull Builder filler(@Nullable MenuItem filler) { this.filler = filler; return this; }

        public @NotNull Menu build() { return new Menu(this); }
    }
}
