package ru.pml.adapter.loader.folia.mc_26_1_2;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.jetbrains.annotations.NotNull;
import ru.pml.api.text.v1.Text;

import java.util.Map;
import java.util.ArrayList;
import java.util.List;

final class FoliaTexts {
    private FoliaTexts() {}

    static @NotNull Component toAdventure(@NotNull Text text) {
        Component out = base(text);
        out = applyStyle(out, text);
        for (Text child : text.children()) {
            out = out.append(toAdventure(child));
        }
        return out;
    }

    private static Component base(Text text) {
        switch (text.type()) {
            case LITERAL:
                return Component.text(text.text());
            case TRANSLATABLE: {
                if (text.args().isEmpty()) return Component.translatable(text.text());
                List<Component> args = new ArrayList<Component>(text.args().size());
                for (Object a : text.args()) {
                    if (a instanceof Text) args.add(toAdventure((Text) a));
                    else if (a instanceof Component) args.add((Component) a);
                    else args.add(Component.text(String.valueOf(a)));
                }
                return Component.translatable(text.text(), args);
            }
            case EMPTY:
            default:
                return Component.empty();
        }
    }

    private static Component applyStyle(Component out, Text text) {
        ru.pml.api.text.v1.TextColor c = text.color();
        if (c != null) {
            TextColor adv = c.name() != null ? NamedTextColor.NAMES.value(c.name()) : null;
            if (adv == null) adv = TextColor.color(c.rgb());
            out = out.color(adv);
        }
        for (Map.Entry<ru.pml.api.text.v1.TextDecoration, Boolean> e : text.decorations().entrySet()) {
            TextDecoration dec = mapDec(e.getKey());
            if (dec == null || e.getValue() == null) continue;
            out = out.decoration(dec, e.getValue().booleanValue());
        }
        if (text.insertion() != null) out = out.insertion(text.insertion());
        if (text.click() != null) {
            try {
                switch (text.click().action()) {
                    case OPEN_URL: out = out.clickEvent(ClickEvent.openUrl(text.click().value())); break;
                    case RUN_COMMAND: out = out.clickEvent(ClickEvent.runCommand(text.click().value())); break;
                    case SUGGEST_COMMAND: out = out.clickEvent(ClickEvent.suggestCommand(text.click().value())); break;
                    case COPY_TO_CLIPBOARD: out = out.clickEvent(ClickEvent.copyToClipboard(text.click().value())); break;
                }
            } catch (Throwable ignored) {}
        }
        if (text.hover() != null) {
            try {
                if (text.hover().action() == ru.pml.api.text.v1.HoverEvent.Action.SHOW_TEXT) {
                    out = out.hoverEvent(HoverEvent.showText(toAdventure(text.hover().value())));
                }
            } catch (Throwable ignored) {}
        }
        return out;
    }

    private static TextDecoration mapDec(ru.pml.api.text.v1.TextDecoration d) {
        if (d == null) return null;
        switch (d) {
            case BOLD: return TextDecoration.BOLD;
            case ITALIC: return TextDecoration.ITALIC;
            case UNDERLINED: return TextDecoration.UNDERLINED;
            case STRIKETHROUGH: return TextDecoration.STRIKETHROUGH;
            case OBFUSCATED: return TextDecoration.OBFUSCATED;
            default: return null;
        }
    }

    static @NotNull ru.pml.api.text.v1.Text fromAdventure(@NotNull Component component) {
        try {
            String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component);
            return ru.pml.api.text.v1.Text.literal(plain == null ? "" : plain);
        } catch (Throwable t) {
            return ru.pml.api.text.v1.Text.empty();
        }
    }
}
