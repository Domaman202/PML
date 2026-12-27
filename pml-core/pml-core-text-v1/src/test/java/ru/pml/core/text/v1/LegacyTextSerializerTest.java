package ru.pml.core.text.v1;

import org.junit.jupiter.api.Test;
import ru.pml.api.text.v1.Text;
import ru.pml.api.text.v1.TextColor;
import ru.pml.api.text.v1.TextDecoration;

import static org.junit.jupiter.api.Assertions.*;

class LegacyTextSerializerTest {

    @Test
    void serializesPlainLiteral() {
        assertEquals("hello", LegacyTextSerializer.serialize(Text.literal("hello")));
    }

    @Test
    void serializesColoredText() {
        String s = LegacyTextSerializer.serialize(Text.literal("hi").color(TextColor.RED));
        assertTrue(s.contains("hi"));
        assertTrue(s.contains("§c"));
    }

    @Test
    void serializesDecorations() {
        String s = LegacyTextSerializer.serialize(Text.literal("X").bold().underlined());
        assertTrue(s.contains("§l"));
        assertTrue(s.contains("§n"));
        assertTrue(s.contains("X"));
    }

    @Test
    void serializesChildren() {
        Text t = Text.literal("A").color(TextColor.GREEN)
                .append(Text.literal("B").color(TextColor.YELLOW));
        String s = LegacyTextSerializer.serialize(t);
        assertTrue(s.contains("A"));
        assertTrue(s.contains("B"));
        assertTrue(s.contains("§a"));
        assertTrue(s.contains("§e"));
    }

    @Test
    void serializesRgbColor() {
        String s = LegacyTextSerializer.serialize(Text.literal("rgb").color(TextColor.hex("#123abc")));
        assertTrue(s.contains("§x"));
        assertTrue(s.contains("rgb"));
    }
}
