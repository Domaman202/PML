package ru.pml.core.item.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Identifier;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.item.v1.ItemService;
import ru.pml.api.text.v1.Text;

import java.util.Objects;

/**
 * Базовая реализация {@link ItemService} с общей переносимой логикой.
 */
public abstract class AbstractItemService implements ItemService {

    @Override
    public boolean isAir(@NotNull Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        String path = itemId.path();
        return "air".equals(path) || "cave_air".equals(path) || "void_air".equals(path);
    }

    @Override
    public boolean isEmpty(@Nullable ItemStack stack) {
        return stack == null || stack.count() <= 0 || isAir(stack.id());
    }

    @Override
    public boolean canMerge(@NotNull ItemStack a, @NotNull ItemStack b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        if (!a.id().equals(b.id())) return false;
        if (a.unbreakable() != b.unbreakable()) return false;
        if (!Objects.equals(a.damage(), b.damage())) return false;
        if (!Objects.equals(a.name(), b.name())) return false;
        if (!a.lore().equals(b.lore())) return false;
        if (!a.enchants().equals(b.enchants())) return false;
        return true;
    }

    @Override
    public @NotNull Text displayName(@NotNull ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        if (stack.name() != null) return stack.name();
        // Best-effort humanized fallback.
        String path = stack.id().path();
        if (path == null || path.isEmpty()) return Text.of(stack.id().toString());
        String pretty = path.replace('_', ' ');
        return Text.of(pretty);
    }
}
