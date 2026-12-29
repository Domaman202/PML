package ru.pml.api.gui.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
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
    private final Identifier id;
    private final Text name;
    private final List<Text> lore;
    private final int count;
    private final Consumer<MenuClick> onClick;

    private MenuItem(Builder b) {
        this.slot = b.slot;
        this.id = b.id;
        this.name = b.name == null ? Text.empty() : b.name;
        this.lore = Collections.unmodifiableList(new ArrayList<Text>(b.lore));
        this.count = b.count;
        this.onClick = b.onClick;
    }

    public static @NotNull Builder builder(int slot) { return new Builder(slot); }

    public int slot() { return slot; }
    public @NotNull Identifier id() { return id; }
    public @NotNull Text name() { return name; }
    public @NotNull List<Text> lore() { return lore; }
    public int count() { return count; }
    public @Nullable Consumer<MenuClick> onClick() { return onClick; }

    public static final class Builder {
        private final int slot;
        private Identifier id = Identifier.mc("stone");
        private Text name = Text.empty();
        private final List<Text> lore = new ArrayList<Text>();
        private int count = 1;
        private Consumer<MenuClick> onClick;

        private Builder(int slot) { this.slot = slot; }

        public @NotNull Builder item(@NotNull String itemId) {
            this.id = Identifier.of(itemId);
            return this;
        }

        public @NotNull Builder id(@NotNull Identifier id) {
            this.id = Objects.requireNonNull(id, "id");
            return this;
        }

        public @NotNull Builder id(@NotNull String id) {
            this.id = Identifier.of(id);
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

        public @NotNull Builder count(int count) {
            this.count = Math.max(1, count);
            return this;
        }

        public @NotNull Builder onClick(@Nullable Consumer<MenuClick> onClick) {
            this.onClick = onClick;
            return this;
        }

        public @NotNull MenuItem build() { return new MenuItem(this); }
    }
}
