package ru.pml.api.text.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Платформенно-независимый текстовый компонент (immutable).
 */
public final class Text {

    public enum ContentType { EMPTY, LITERAL, TRANSLATABLE }

    private final ContentType type;
    private final String text; // literal text or translation key
    private final List<Object> args; // translatable args (String/Text/Number/Boolean)
    private final TextColor color;
    private final Map<TextDecoration, Boolean> decorations;
    private final ClickEvent click;
    private final HoverEvent hover;
    private final String insertion;
    private final List<Text> children;

    private Text(Builder b) {
        this.type = b.type;
        this.text = b.text == null ? "" : b.text;
        this.args = b.args == null ? Collections.<Object>emptyList() : Collections.unmodifiableList(new ArrayList<Object>(b.args));
        this.color = b.color;
        this.decorations = b.decorations == null || b.decorations.isEmpty()
                ? Collections.<TextDecoration, Boolean>emptyMap()
                : Collections.unmodifiableMap(new EnumMap<TextDecoration, Boolean>(b.decorations));
        this.click = b.click;
        this.hover = b.hover;
        this.insertion = b.insertion;
        this.children = b.children == null || b.children.isEmpty()
                ? Collections.<Text>emptyList()
                : Collections.unmodifiableList(new ArrayList<Text>(b.children));
    }

    public static @NotNull Text empty() { return new Builder(ContentType.EMPTY, "").build(); }
    public static @NotNull Text literal(@NotNull String text) { return new Builder(ContentType.LITERAL, text).build(); }
    public static @NotNull Text translatable(@NotNull String key, Object... args) {
        Builder b = new Builder(ContentType.TRANSLATABLE, key);
        if (args != null) b.args = Arrays.asList(args);
        return b.build();
    }
    public static @NotNull Text of(@Nullable Object value) {
        if (value == null) return empty();
        if (value instanceof Text) return (Text) value;
        return literal(String.valueOf(value));
    }

    public @NotNull ContentType type() { return type; }
    public @NotNull String text() { return text; }
    public @NotNull List<Object> args() { return args; }
    public @Nullable TextColor color() { return color; }
    public @NotNull Map<TextDecoration, Boolean> decorations() { return decorations; }
    public @Nullable ClickEvent click() { return click; }
    public @Nullable HoverEvent hover() { return hover; }
    public @Nullable String insertion() { return insertion; }
    public @NotNull List<Text> children() { return children; }

    public boolean isEmpty() {
        if (type == ContentType.EMPTY && children.isEmpty()) return true;
        if (type == ContentType.LITERAL && (text == null || text.isEmpty()) && color == null && decorations.isEmpty() && click == null && hover == null && insertion == null && children.isEmpty()) return true;
        return false;
    }

    public @NotNull Text color(@Nullable TextColor color) { return toBuilder().color(color).build(); }
    public @NotNull Text decorate(@NotNull TextDecoration decoration, boolean value) { return toBuilder().decoration(decoration, value).build(); }
    public @NotNull Text bold() { return decorate(TextDecoration.BOLD, true); }
    public @NotNull Text italic() { return decorate(TextDecoration.ITALIC, true); }
    public @NotNull Text underlined() { return decorate(TextDecoration.UNDERLINED, true); }
    public @NotNull Text strikethrough() { return decorate(TextDecoration.STRIKETHROUGH, true); }
    public @NotNull Text obfuscated() { return decorate(TextDecoration.OBFUSCATED, true); }
    public @NotNull Text click(@Nullable ClickEvent click) { return toBuilder().click(click).build(); }
    public @NotNull Text hover(@Nullable HoverEvent hover) { return toBuilder().hover(hover).build(); }
    public @NotNull Text insertion(@Nullable String insertion) { return toBuilder().insertion(insertion).build(); }

    public @NotNull Text append(@NotNull Text child) {
        Objects.requireNonNull(child, "child");
        Builder b = toBuilder();
        if (b.children == null) b.children = new ArrayList<Text>();
        b.children.add(child);
        return b.build();
    }

    public @NotNull Text append(@NotNull String literal) { return append(Text.literal(literal)); }

    public @NotNull String toPlain() {
        StringBuilder sb = new StringBuilder();
        appendPlain(sb);
        return sb.toString();
    }

    private void appendPlain(StringBuilder sb) {
        if (type == ContentType.LITERAL || type == ContentType.TRANSLATABLE) {
            if (type == ContentType.TRANSLATABLE) {
                // Minimal fallback: key + args
                sb.append(text);
                if (!args.isEmpty()) {
                    sb.append("{");
                    for (int i = 0; i < args.size(); i++) {
                        if (i > 0) sb.append(", ");
                        Object a = args.get(i);
                        sb.append(a instanceof Text ? ((Text) a).toPlain() : String.valueOf(a));
                    }
                    sb.append("}");
                }
            } else {
                sb.append(text);
            }
        }
        for (Text child : children) child.appendPlain(sb);
    }

    @Override
    public String toString() {
        return toPlain();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Text)) return false;
        Text other = (Text) o;
        return type == other.type
                && Objects.equals(text, other.text)
                && Objects.equals(args, other.args)
                && Objects.equals(color, other.color)
                && Objects.equals(decorations, other.decorations)
                && Objects.equals(click, other.click)
                && Objects.equals(hover, other.hover)
                && Objects.equals(insertion, other.insertion)
                && Objects.equals(children, other.children);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, text, args, color, decorations, click, hover, insertion, children);
    }

    public Builder toBuilder() {
        Builder b = new Builder(type, text);
        b.args = args.isEmpty() ? null : new ArrayList<Object>(args);
        b.color = color;
        b.decorations = decorations.isEmpty() ? null : new EnumMap<TextDecoration, Boolean>(decorations);
        b.click = click;
        b.hover = hover;
        b.insertion = insertion;
        b.children = children.isEmpty() ? null : new ArrayList<Text>(children);
        return b;
    }

    public static final class Builder {
        private final ContentType type;
        private final String text;
        private List<Object> args;
        private TextColor color;
        private Map<TextDecoration, Boolean> decorations;
        private ClickEvent click;
        private HoverEvent hover;
        private String insertion;
        private List<Text> children;

        private Builder(ContentType type, String text) {
            this.type = type == null ? ContentType.EMPTY : type;
            this.text = text == null ? "" : text;
        }

        public @NotNull Builder color(@Nullable TextColor color) { this.color = color; return this; }
        public @NotNull Builder decoration(@NotNull TextDecoration decoration, boolean value) {
            if (decoration == null) return this;
            if (decorations == null) decorations = new EnumMap<TextDecoration, Boolean>(TextDecoration.class);
            decorations.put(decoration, Boolean.valueOf(value));
            return this;
        }
        public @NotNull Builder click(@Nullable ClickEvent click) { this.click = click; return this; }
        public @NotNull Builder hover(@Nullable HoverEvent hover) { this.hover = hover; return this; }
        public @NotNull Builder insertion(@Nullable String insertion) { this.insertion = insertion; return this; }
        public @NotNull Builder append(@NotNull Text child) {
            if (child == null) return this;
            if (children == null) children = new ArrayList<Text>();
            children.add(child);
            return this;
        }
        public @NotNull Text build() { return new Text(this); }
    }
}
