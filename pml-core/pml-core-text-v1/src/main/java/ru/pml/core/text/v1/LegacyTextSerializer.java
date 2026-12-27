package ru.pml.core.text.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.text.v1.Text;
import ru.pml.api.text.v1.TextColor;
import ru.pml.api.text.v1.TextDecoration;

import java.util.Locale;
import java.util.Map;

/**
 * Сериализация {@link Text} в legacy-строку с §-кодами (для fallback/консоли/Bukkit).
 */
public final class LegacyTextSerializer {

    private LegacyTextSerializer() {}

    public static @NotNull String serialize(@NotNull Text text) {
        StringBuilder out = new StringBuilder();
        append(out, text, new State());
        return out.toString();
    }

    private static final class State {
        TextColor color;
        boolean bold, italic, underlined, strikethrough, obfuscated;
        boolean dirty = true;
    }

    private static void append(StringBuilder out, Text text, State state) {
        if (text == null) return;
        // Apply style
        boolean hasStyle = text.color() != null || !text.decorations().isEmpty();
        if (hasStyle) {
            // reset then apply (simple and safe)
            out.append('§').append('r');
            state.color = null;
            state.bold = state.italic = state.underlined = state.strikethrough = state.obfuscated = false;
        }
        TextColor c = text.color();
        if (c != null) {
            appendColor(out, c);
            state.color = c;
        }
        for (Map.Entry<TextDecoration, Boolean> e : text.decorations().entrySet()) {
            if (!Boolean.TRUE.equals(e.getValue())) continue;
            switch (e.getKey()) {
                case BOLD: out.append("§l"); state.bold = true; break;
                case ITALIC: out.append("§o"); state.italic = true; break;
                case UNDERLINED: out.append("§n"); state.underlined = true; break;
                case STRIKETHROUGH: out.append("§m"); state.strikethrough = true; break;
                case OBFUSCATED: out.append("§k"); state.obfuscated = true; break;
            }
        }

        if (text.type() == Text.ContentType.LITERAL) {
            out.append(text.text());
        } else if (text.type() == Text.ContentType.TRANSLATABLE) {
            // fallback: key [args]
            out.append(text.text());
            if (!text.args().isEmpty()) {
                out.append("{");
                for (int i = 0; i < text.args().size(); i++) {
                    if (i > 0) out.append(", ");
                    Object a = text.args().get(i);
                    if (a instanceof Text) out.append(serialize((Text) a));
                    else out.append(String.valueOf(a));
                }
                out.append("}");
            }
        }

        for (Text child : text.children()) {
            // children inherit by our emit strategy? we reset per styled component; for simplicity emit child separately.
            append(out, child, state);
            // after child, if child had style we may have reset; parent style not restored automatically except by next styled node.
            // Simple fix: if parent had style, re-emit parent style after child.
            if (hasStyle) {
                out.append('§').append('r');
                if (c != null) appendColor(out, c);
                for (Map.Entry<TextDecoration, Boolean> e : text.decorations().entrySet()) {
                    if (!Boolean.TRUE.equals(e.getValue())) continue;
                    switch (e.getKey()) {
                        case BOLD: out.append("§l"); break;
                        case ITALIC: out.append("§o"); break;
                        case UNDERLINED: out.append("§n"); break;
                        case STRIKETHROUGH: out.append("§m"); break;
                        case OBFUSCATED: out.append("§k"); break;
                    }
                }
            }
        }
    }

    private static void appendColor(StringBuilder out, TextColor c) {
        String name = c.name();
        if (name != null) {
            String code = legacyCode(name);
            if (code != null) { out.append('§').append(code); return; }
        }
        // RGB: §x§R§R§G§G§B§B
        String hex = String.format(Locale.ROOT, "%06x", Integer.valueOf(c.rgb() & 0xFFFFFF));
        out.append("§x");
        for (int i = 0; i < hex.length(); i++) {
            out.append('§').append(hex.charAt(i));
        }
    }

    private static String legacyCode(String name) {
        switch (name) {
            case "black": return "0";
            case "dark_blue": return "1";
            case "dark_green": return "2";
            case "dark_aqua": return "3";
            case "dark_red": return "4";
            case "dark_purple": return "5";
            case "gold": return "6";
            case "gray": return "7";
            case "dark_gray": return "8";
            case "blue": return "9";
            case "green": return "a";
            case "aqua": return "b";
            case "red": return "c";
            case "light_purple": return "d";
            case "yellow": return "e";
            case "white": return "f";
            default: return null;
        }
    }
}
