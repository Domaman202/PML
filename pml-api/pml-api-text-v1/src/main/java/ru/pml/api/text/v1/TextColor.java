package ru.pml.api.text.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Цвет текста (именованный или RGB).
 */
public final class TextColor {

    public static final TextColor BLACK = named("black", 0x000000);
    public static final TextColor DARK_BLUE = named("dark_blue", 0x0000AA);
    public static final TextColor DARK_GREEN = named("dark_green", 0x00AA00);
    public static final TextColor DARK_AQUA = named("dark_aqua", 0x00AAAA);
    public static final TextColor DARK_RED = named("dark_red", 0xAA0000);
    public static final TextColor DARK_PURPLE = named("dark_purple", 0xAA00AA);
    public static final TextColor GOLD = named("gold", 0xFFAA00);
    public static final TextColor GRAY = named("gray", 0xAAAAAA);
    public static final TextColor DARK_GRAY = named("dark_gray", 0x555555);
    public static final TextColor BLUE = named("blue", 0x5555FF);
    public static final TextColor GREEN = named("green", 0x55FF55);
    public static final TextColor AQUA = named("aqua", 0x55FFFF);
    public static final TextColor RED = named("red", 0xFF5555);
    public static final TextColor LIGHT_PURPLE = named("light_purple", 0xFF55FF);
    public static final TextColor YELLOW = named("yellow", 0xFFFF55);
    public static final TextColor WHITE = named("white", 0xFFFFFF);

    private final String name; // nullable for rgb-only
    private final int rgb;

    private TextColor(@Nullable String name, int rgb) {
        this.name = name == null ? null : name.toLowerCase(Locale.ROOT);
        this.rgb = rgb & 0xFFFFFF;
    }

    public static @NotNull TextColor named(@NotNull String name, int rgb) {
        return new TextColor(name, rgb);
    }

    public static @NotNull TextColor rgb(int rgb) {
        return new TextColor(null, rgb);
    }

    public static @NotNull TextColor hex(@NotNull String hex) {
        String s = hex == null ? "" : hex.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
        if (s.length() != 6) throw new IllegalArgumentException("Invalid hex color: " + hex);
        return rgb(Integer.parseInt(s, 16));
    }

    public static @Nullable TextColor byName(@Nullable String name) {
        if (name == null) return null;
        String n = name.trim().toLowerCase(Locale.ROOT);
        switch (n) {
            case "black": return BLACK;
            case "dark_blue": return DARK_BLUE;
            case "dark_green": return DARK_GREEN;
            case "dark_aqua": return DARK_AQUA;
            case "dark_red": return DARK_RED;
            case "dark_purple": return DARK_PURPLE;
            case "gold": return GOLD;
            case "gray":
            case "grey": return GRAY;
            case "dark_gray":
            case "dark_grey": return DARK_GRAY;
            case "blue": return BLUE;
            case "green": return GREEN;
            case "aqua": return AQUA;
            case "red": return RED;
            case "light_purple": return LIGHT_PURPLE;
            case "yellow": return YELLOW;
            case "white": return WHITE;
            default: return null;
        }
    }

    public @Nullable String name() { return name; }
    public int rgb() { return rgb; }

    public @NotNull String asHex() {
        String s = Integer.toHexString(rgb).toLowerCase(Locale.ROOT);
        while (s.length() < 6) s = "0" + s;
        return "#" + s;
    }

    @Override
    public String toString() {
        return name != null ? name : asHex();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TextColor)) return false;
        TextColor that = (TextColor) o;
        return rgb == that.rgb && (name == null ? that.name == null : name.equals(that.name));
    }

    @Override
    public int hashCode() {
        return 31 * (name == null ? 0 : name.hashCode()) + rgb;
    }
}
