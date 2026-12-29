package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Неизменяемое описание элемента меню.
 */
@Stable
public final class MenuItem {
    private final int slot;
    private final String itemId;
    private final Text name;
    private final List<Text> lore;
    private final int amount;
    private final Consumer<MenuClick> onClick;

    private MenuItem(Builder b) {
        this.slot = b.slot;
        this.itemId = b.itemId;
        this.name = b.name == null ? Text.empty() : b.name;
        this.lore = Collections.unmodifiableList(new ArrayList<Text>(b.lore));
        this.amount = b.amount;
        this.onClick = b.onClick;
    }

    public static @NotNull Builder builder(int slot) { return new Builder(slot); }

    public int slot() { return slot; }
    public @NotNull String itemId() { return itemId; }
    public @NotNull Text name() { return name; }
    public @NotNull List<Text> lore() { return lore; }
    public int amount() { return amount; }
    public @Nullable Consumer<MenuClick> onClick() { return onClick; }

    public static final class Builder {
        private final int slot;
        private String itemId = "minecraft:stone";
        private Text name = Text.empty();
        private final List<Text> lore = new ArrayList<Text>();
        private int amount = 1;
        private Consumer<MenuClick> onClick;

        private Builder(int slot) {
            if (slot < 0) throw new IllegalArgumentException("slot must be >= 0");
            this.slot = slot;
        }

        public @NotNull Builder item(@NotNull String itemId) {
            this.itemId = Objects.requireNonNull(itemId, "itemId");
            return this;
        }

        public @NotNull Builder name(@NotNull Text name) {
            this.name = Objects.requireNonNull(name, "name");
            return this;
        }

        public @NotNull Builder lore(@NotNull List<? extends Text> lore) {
            this.lore.clear();
            if (lore != null) this.lore.addAll(lore);
            return this;
        }

        public @NotNull Builder addLore(@NotNull Text line) {
            this.lore.add(Objects.requireNonNull(line, "line"));
            return this;
        }

        public @NotNull Builder amount(int amount) {
            this.amount = Math.max(1, amount);
            return this;
        }

        public @NotNull Builder onClick(@Nullable Consumer<MenuClick> onClick) {
            this.onClick = onClick;
            return this;
        }

        public @NotNull MenuItem build() { return new MenuItem(this); }
    }
}
