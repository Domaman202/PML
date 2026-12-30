package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.text.v1.Text;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Неизменяемое описание элемента меню.
 */
@Stable
public final class MenuItem {
    private final int slot;
    private final ItemStack item;
    private final Consumer<MenuClick> onClick;

    private MenuItem(int slot, ItemStack item, Consumer<MenuClick> onClick) {
        this.slot = slot;
        this.item = Objects.requireNonNull(item, "item");
        this.onClick = onClick;
    }

    public static @NotNull Builder builder(int slot) { return new Builder(slot); }
    public static @NotNull MenuItem of(int slot, @NotNull ItemStack item) { return new MenuItem(slot, item, null); }
    public static @NotNull MenuItem of(int slot, @NotNull ItemStack item, @Nullable Consumer<MenuClick> onClick) { return new MenuItem(slot, item, onClick); }
    /** Удобный alias для кнопки. */
    public static @NotNull MenuItem button(int slot, @NotNull ItemStack item, @Nullable Consumer<MenuClick> onClick) { return of(slot, item, onClick); }

    public int slot() { return slot; }
    public @NotNull ItemStack item() { return item; }
    public @Nullable Consumer<MenuClick> onClick() { return onClick; }

    public static final class Builder {
        private final int slot;
        private ItemStack.Builder item = ItemStack.builder("minecraft:stone");
        private ItemStack explicit;
        private Consumer<MenuClick> onClick;

        private Builder(int slot) { this.slot = slot; }

        public @NotNull Builder item(@NotNull ItemStack item) {
            this.explicit = Objects.requireNonNull(item, "item");
            this.item = ItemStack.builder(item.id()).count(item.count()).name(item.name()).lore(item.lore()).enchants(item.enchants()).damage(item.damage()).unbreakable(item.unbreakable());
            return this;
        }

        public @NotNull Builder item(@NotNull String itemId) {
            this.explicit = null;
            ItemStack cur = this.item.build();
            this.item = ItemStack.builder(itemId).count(cur.count()).name(cur.name()).lore(cur.lore()).enchants(cur.enchants()).damage(cur.damage()).unbreakable(cur.unbreakable());
            return this;
        }

        // Convenience delegates (GUI ergonomics) - keep MenuItem as ItemStack wrapper.
        public @NotNull Builder name(@NotNull Text name) { this.item.name(name); this.explicit = null; return this; }
        public @NotNull Builder lore(@NotNull java.util.List<? extends Text> lore) { this.item.lore(lore); this.explicit = null; return this; }
        public @NotNull Builder addLore(@NotNull Text line) { this.item.addLore(line); this.explicit = null; return this; }
        public @NotNull Builder count(int count) { this.item.count(count); this.explicit = null; return this; }

        public @NotNull Builder onClick(@Nullable Consumer<MenuClick> onClick) {
            this.onClick = onClick;
            return this;
        }

        public @NotNull MenuItem build() { return new MenuItem(slot, item.build(), onClick); }
    }
}
