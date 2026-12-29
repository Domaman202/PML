package ru.pml.api.inventory.v2;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final Map<String, Integer> enchants;
    private final Map<String, String> components;
    private final boolean glint;
    private final Integer customModelData;

    private ItemStack(Builder b) {
        this.itemId = b.itemId;
        this.amount = b.amount;
        this.name = b.name;
        this.lore = Collections.unmodifiableList(new ArrayList<Text>(b.lore));
        this.enchants = Collections.unmodifiableMap(new LinkedHashMap<String, Integer>(b.enchants));
        this.components = Collections.unmodifiableMap(new LinkedHashMap<String, String>(b.components));
        this.glint = b.glint;
        this.customModelData = b.customModelData;
    }

    public static @NotNull Builder builder(@NotNull String itemId) { return new Builder(itemId); }

    public static @NotNull ItemStack of(@NotNull String itemId) { return builder(itemId).build(); }
    public static @NotNull ItemStack of(@NotNull String itemId, int amount) { return builder(itemId).amount(amount).build(); }

    public @NotNull String itemId() { return itemId; }
    /** Количество (>=1). Для значений больше max-stack используйте {@link #split(int)}. */
    public int amount() { return amount; }
    public int count() { return amount; }
    public @Nullable Text name() { return name; }
    public @NotNull List<Text> lore() { return lore; }
    /** Чары/энчанты: id -> уровень. */
    public @NotNull Map<String, Integer> enchants() { return enchants; }
    /** Компоненты/NBT-подобные данные (строковое переносимое представление). */
    public @NotNull Map<String, String> components() { return components; }
    public boolean glint() { return glint; }
    public @Nullable Integer customModelData() { return customModelData; }

    public @NotNull Builder toBuilder() {
        Builder b = builder(itemId).amount(amount).name(name).lore(lore).glint(glint);
        b.enchants.putAll(enchants);
        b.components.putAll(components);
        b.customModelData = customModelData;
        return b;
    }

    public @NotNull ItemStack withAmount(int amount) { return toBuilder().amount(amount).build(); }

    /**
     * Делит стак на части по maxStackSize (стандартное поведение > max-stack).
     * @param maxStackSize максимальный размер стака (<=0 трактуется как 64)
     */
    public @NotNull List<ItemStack> split(int maxStackSize) {
        int max = maxStackSize <= 0 ? 64 : maxStackSize;
        List<ItemStack> out = new ArrayList<ItemStack>();
        int left = Math.max(1, amount);
        while (left > 0) {
            int take = Math.min(max, left);
            out.add(withAmount(take));
            left -= take;
        }
        return out;
    }

    public static final class Builder {
        private String itemId;
        private int amount = 1;
        private Text name;
        private final List<Text> lore = new ArrayList<Text>();
        private final Map<String, Integer> enchants = new LinkedHashMap<String, Integer>();
        private final Map<String, String> components = new LinkedHashMap<String, String>();
        private boolean glint;
        private Integer customModelData;

        private Builder(String itemId) { this.itemId = Objects.requireNonNull(itemId, "itemId"); }
        public @NotNull Builder itemId(@NotNull String itemId) { this.itemId = Objects.requireNonNull(itemId, "itemId"); return this; }
        public @NotNull Builder amount(int amount) { this.amount = Math.max(1, amount); return this; }
        public @NotNull Builder name(@Nullable Text name) { this.name = name; return this; }
        public @NotNull Builder lore(@NotNull List<? extends Text> lore) { this.lore.clear(); if (lore != null) this.lore.addAll(lore); return this; }
        public @NotNull Builder addLore(@NotNull Text line) { this.lore.add(Objects.requireNonNull(line, "line")); return this; }
        public @NotNull Builder enchant(@NotNull String enchantId, int level) {
            if (enchantId != null && !enchantId.trim().isEmpty()) enchants.put(enchantId.trim(), Math.max(1, level));
            return this;
        }
        public @NotNull Builder enchants(@NotNull Map<String, Integer> enchants) {
            this.enchants.clear();
            if (enchants != null) {
                for (Map.Entry<String, Integer> e : enchants.entrySet()) enchant(e.getKey(), e.getValue() == null ? 1 : e.getValue());
            }
            return this;
        }
        /** Компонент/NBT-подобное поле (строковое переносимое значение). */
        public @NotNull Builder component(@NotNull String key, @NotNull String value) {
            if (key != null && !key.trim().isEmpty() && value != null) components.put(key.trim(), value);
            return this;
        }
        public @NotNull Builder components(@NotNull Map<String, String> components) {
            this.components.clear();
            if (components != null) {
                for (Map.Entry<String, String> e : components.entrySet()) component(e.getKey(), e.getValue());
            }
            return this;
        }
        public @NotNull Builder glint(boolean glint) { this.glint = glint; return this; }
        public @NotNull Builder customModelData(@Nullable Integer customModelData) { this.customModelData = customModelData; return this; }
        public @NotNull ItemStack build() { return new ItemStack(this); }
    }
}
