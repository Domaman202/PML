package ru.pml.adapter.loader.fabric.mc_26_1_2;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.text.v1.Text;
import ru.pml.api.text.v1.TextColor;
import ru.pml.api.text.v1.TextDecoration;

import java.util.Map;
import java.net.URI;

final class FabricTexts {

    private FabricTexts() {}

    static @NotNull Component toMinecraft(@NotNull Text text) {
        MutableComponent out = base(text);
        applyStyle(out, text);
        for (Text child : text.children()) {
            out.append(toMinecraft(child));
        }
        return out;
    }

    private static MutableComponent base(Text text) {
        switch (text.type()) {
            case LITERAL:
                return Component.literal(text.text());
            case TRANSLATABLE: {
                Object[] args = new Object[text.args().size()];
                for (int i = 0; i < text.args().size(); i++) {
                    Object a = text.args().get(i);
                    args[i] = (a instanceof Text) ? toMinecraft((Text) a) : a;
                }
                return Component.translatable(text.text(), args);
            }
            case EMPTY:
            default:
                return Component.empty();
        }
    }

    private static void applyStyle(MutableComponent out, Text text) {
        Style style = out.getStyle();
        TextColor color = text.color();
        if (color != null) {
            // Prefer named color when possible
            net.minecraft.network.chat.TextColor mc = net.minecraft.network.chat.TextColor.fromRgb(color.rgb());
            style = style.withColor(mc);
        }
        for (Map.Entry<TextDecoration, Boolean> e : text.decorations().entrySet()) {
            Boolean v = e.getValue();
            if (v == null) continue;
            switch (e.getKey()) {
                case BOLD: style = style.withBold(v); break;
                case ITALIC: style = style.withItalic(v); break;
                case UNDERLINED: style = style.withUnderlined(v); break;
                case STRIKETHROUGH: style = style.withStrikethrough(v); break;
                case OBFUSCATED: style = style.withObfuscated(v); break;
            }
        }
        if (text.insertion() != null) {
            style = style.withInsertion(text.insertion());
        }
        if (text.click() != null) {
            style = applyClick(style, text.click());
        }
        if (text.hover() != null) {
            style = applyHover(style, text.hover());
        }
        out.setStyle(style);
    }

    private static Style applyClick(Style style, ru.pml.api.text.v1.ClickEvent click) {
        try {
            String v = click.value();
            switch (click.action()) {
                case OPEN_URL:
                    return style.withClickEvent(new net.minecraft.network.chat.ClickEvent.OpenUrl(URI.create(v)));
                case RUN_COMMAND:
                    return style.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand(v));
                case SUGGEST_COMMAND:
                    return style.withClickEvent(new net.minecraft.network.chat.ClickEvent.SuggestCommand(v));
                case COPY_TO_CLIPBOARD:
                    return style.withClickEvent(new net.minecraft.network.chat.ClickEvent.CopyToClipboard(v));
                default:
                    return style;
            }
        } catch (Throwable t) {
            return style;
        }
    }

    private static Style applyHover(Style style, ru.pml.api.text.v1.HoverEvent hover) {
        try {
            if (hover.action() == ru.pml.api.text.v1.HoverEvent.Action.SHOW_TEXT) {
                return style.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(toMinecraft(hover.value())));
            }
            return style;
        } catch (Throwable t) {
            return style;
        }
    }

    static @NotNull Text fromMinecraft(@NotNull Component component) {
        try {
            // Best-effort: preserve visible text. (Full style round-trip is not required for item metadata.)
            String s = component.getString();
            return Text.literal(s == null ? "" : s);
        } catch (Throwable t) {
            return Text.empty();
        }
    }
}
