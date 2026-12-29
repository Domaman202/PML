package ru.pml.api.inventory.v2;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Переносимое представление предмета (v2).
 */
@Stable
public final class ItemStack {
    private final String itemId;
    private final int amount;
    private final Text name;
    private final List<Text> lore;

    private ItemStack(Builder b) {
        this.itemId = b.itemId;
        this.amount = b.amount;
        this.name = b.name;
        this.lore = Collections.unmodifiableList(new ArrayList<Text>(b.lore));
    }

    public static @NotNull Builder builder(@NotNull String itemId) { return new Builder(itemId); }

    public static @NotNull ItemStack of(@NotNull String itemId) { return builder(itemId).build(); }
    public static @NotNull ItemStack of(@NotNull String itemId, int amount) { return builder(itemId).amount(amount).build(); }

    public @NotNull String itemId() { return itemId; }
    public int amount() { return amount; }
    public @Nullable Text name() { return name; }
    public @NotNull List<Text> lore() { return lore; }

    public static final class Builder {
        private String itemId;
        private int amount = 1;
        private Text name;
        private final List<Text> lore = new ArrayList<Text>();

        private Builder(String itemId) { this.itemId = Objects.requireNonNull(itemId, "itemId"); }
        public @NotNull Builder itemId(@NotNull String itemId) { this.itemId = Objects.requireNonNull(itemId, "itemId"); return this; }
        public @NotNull Builder amount(int amount) { this.amount = Math.max(1, amount); return this; }
        public @NotNull Builder name(@Nullable Text name) { this.name = name; return this; }
        public @NotNull Builder lore(@NotNull List<? extends Text> lore) { this.lore.clear(); if (lore != null) this.lore.addAll(lore); return this; }
        public @NotNull Builder addLore(@NotNull Text line) { this.lore.add(Objects.requireNonNull(line, "line")); return this; }
        public @NotNull ItemStack build() { return new ItemStack(this); }
    }
}
