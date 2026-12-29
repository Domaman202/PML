package ru.pml.api.inventory.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Универсальное переносимое представление предмета для кросс-версийных модов.
 *
 * <p>Содержит только поля, которые можно поддержать во всех целевых версиях (1.7.10/1.12.2/1.16.4+)
 * best-effort через адаптеры платформы.</p>
 */
@Stable
public final class ItemStack {
    private final Identifier id;
    private final int count;
    private final Text name;
    private final List<Text> lore;
    private final Map<String, Integer> enchants;
    private final Integer damage;
    private final Integer legacyData;
    private final boolean unbreakable;

    private ItemStack(Builder b) {
        this.id = b.id;
        this.count = b.count;
        this.name = b.name;
        this.lore = Collections.unmodifiableList(new ArrayList<Text>(b.lore));
        this.enchants = Collections.unmodifiableMap(new LinkedHashMap<String, Integer>(b.enchants));
        this.damage = b.damage;
        this.legacyData = b.legacyData;
        this.unbreakable = b.unbreakable;
    }

    public static @NotNull Builder builder(@NotNull Identifier id) { return new Builder(id); }
    public static @NotNull Builder builder(@NotNull String id) { return new Builder(Identifier.of(id)); }
    public static @NotNull ItemStack of(@NotNull Identifier id) { return builder(id).build(); }
    public static @NotNull ItemStack of(@NotNull String id) { return builder(id).build(); }
    public static @NotNull ItemStack of(@NotNull String id, int count) { return builder(id).count(count).build(); }
    public static @NotNull ItemStack of(@NotNull Identifier id, int count) { return builder(id).count(count).build(); }
    public static @NotNull ItemStack of(@NotNull String id, int count, int legacyData) {
        return builder(id).count(count).legacyData(Integer.valueOf(legacyData)).build();
    }

    /** Namespaced item id (например minecraft:stone). */
    public @NotNull Identifier id() { return id; }
    /** Количество (>=1). */
    public int count() { return count; }
    public @Nullable Text name() { return name; }
    public @NotNull List<Text> lore() { return lore; }
    /** Чары/энчанты: id -> уровень. */
    public @NotNull Map<String, Integer> enchants() { return enchants; }
    /** Повреждение/прочность (durability damage), если применимо. */
    public @Nullable Integer damage() { return damage; }
    /** Legacy metadata/data value (1.7.10/1.12.2 варианты предметов), если применимо. */
    public @Nullable Integer legacyData() { return legacyData; }
    public boolean unbreakable() { return unbreakable; }

    public @NotNull Builder toBuilder() {
        Builder b = builder(id).count(count).name(name).lore(lore).damage(damage).legacyData(legacyData).unbreakable(unbreakable);
        b.enchants.putAll(enchants);
        return b;
    }

    public @NotNull ItemStack withCount(int count) { return toBuilder().count(count).build(); }
    public @NotNull ItemStack withDamage(@Nullable Integer damage) { return toBuilder().damage(damage).build(); }
    public @NotNull ItemStack withLegacyData(@Nullable Integer legacyData) { return toBuilder().legacyData(legacyData).build(); }

    /**
     * Делит стак на части по maxStackSize.
     * @param maxStackSize максимальный размер стака (<=0 трактуется как 64)
     */
    public @NotNull List<ItemStack> split(int maxStackSize) {
        int max = maxStackSize <= 0 ? 64 : maxStackSize;
        List<ItemStack> out = new ArrayList<ItemStack>();
        int left = Math.max(1, count);
        while (left > 0) {
            int take = Math.min(max, left);
            out.add(withCount(take));
            left -= take;
        }
        return out;
    }

    public static final class Builder {
        private Identifier id;
        private int count = 1;
        private Text name;
        private final List<Text> lore = new ArrayList<Text>();
        private final Map<String, Integer> enchants = new LinkedHashMap<String, Integer>();
        private Integer damage;
        private Integer legacyData;
        private boolean unbreakable;

        private Builder(Identifier id) { this.id = Objects.requireNonNull(id, "id"); }
        public @NotNull Builder id(@NotNull Identifier id) { this.id = Objects.requireNonNull(id, "id"); return this; }
        public @NotNull Builder id(@NotNull String id) { this.id = Identifier.of(id); return this; }
        public @NotNull Builder count(int count) { this.count = Math.max(1, count); return this; }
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
        public @NotNull Builder damage(@Nullable Integer damage) { this.damage = damage; return this; }
        public @NotNull Builder legacyData(@Nullable Integer legacyData) { this.legacyData = legacyData; return this; }
        public @NotNull Builder unbreakable(boolean unbreakable) { this.unbreakable = unbreakable; return this; }
        public @NotNull ItemStack build() { return new ItemStack(this); }
    }
}
