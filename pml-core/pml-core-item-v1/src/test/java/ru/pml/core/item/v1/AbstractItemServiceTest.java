package ru.pml.core.item.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.base.Identifier;
import ru.pml.api.inventory.v1.ItemStack;
import ru.pml.api.text.v1.Text;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AbstractItemServiceTest {
    static final class TestItemService extends AbstractItemService {
        @Override public boolean isEmpty(Object nativeStack) { return nativeStack == null; }
        @Override public int maxStackSize(Identifier itemId) { return 64; }
        @Override public Optional<ItemStack> toPortable(Object nativeStack) { return Optional.empty(); }
        @Override public Optional<Object> toNative(ItemStack stack) { return Optional.empty(); }
        @Override public boolean isSameItem(Object nativeStack, Identifier itemId) { return false; }
        @Override public Optional<Object> copyNative(Object nativeStack) { return Optional.empty(); }
    }

    private final TestItemService svc = new TestItemService();

    @Test
    void emptyAndAir() {
        assertTrue(svc.isAir(Identifier.mc("air")));
        assertTrue(svc.isAir(Identifier.mc("cave_air")));
        assertFalse(svc.isAir(Identifier.mc("stone")));
        assertTrue(svc.isEmpty((ItemStack) null));
        assertTrue(svc.isEmpty(ItemStack.of(Identifier.mc("air"), 1)));
        assertFalse(svc.isEmpty(ItemStack.of(Identifier.mc("stone"), 1)));
    }

    @Test
    void mergeRules() {
        ItemStack a = ItemStack.builder(Identifier.mc("stone")).count(1).name(Text.of("x")).build();
        ItemStack b = ItemStack.builder(Identifier.mc("stone")).count(2).name(Text.of("x")).build();
        ItemStack c = ItemStack.builder(Identifier.mc("stone")).count(2).name(Text.of("y")).build();
        ItemStack d = ItemStack.builder(Identifier.mc("dirt")).count(2).name(Text.of("x")).build();
        assertTrue(svc.canMerge(a, b));
        assertFalse(svc.canMerge(a, c));
        assertFalse(svc.canMerge(a, d));
    }

    @Test
    void displayNameFallback() {
        ItemStack named = ItemStack.builder(Identifier.mc("stone")).name(Text.of("My Stone")).build();
        ItemStack plain = ItemStack.of(Identifier.mc("diamond_sword"), 1);
        assertEquals("My Stone", svc.displayName(named).toPlain());
        assertEquals("diamond sword", svc.displayName(plain).toPlain());
    }
}
