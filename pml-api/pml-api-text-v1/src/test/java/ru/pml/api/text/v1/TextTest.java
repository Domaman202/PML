package ru.pml.api.text.v1;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextTest {
    @Test
    void literalAndPlain() {
        Text t = Text.literal("hello").color(TextColor.RED).append(Text.literal(" world"));
        assertEquals("hello world", t.toPlain());
    }

    @Test
    void translatablePlainFallback() {
        Text t = Text.translatable("test.key", "a", 2);
        assertTrue(t.toPlain().contains("test.key"));
        assertTrue(t.toPlain().contains("a"));
    }

    @Test
    void builderCopiesChildren() {
        Text a = Text.literal("a");
        Text b = a.append(Text.literal("b"));
        assertEquals(0, a.children().size());
        assertEquals(1, b.children().size());
        assertEquals("ab", b.toPlain());
    }
}
