package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Неизменяемая модель sidebar (scoreboard): заголовок и строки.
 */
public final class Sidebar {

    private final Text title;
    private final List<Text> lines;

    private Sidebar(Builder builder) {
        this.title = builder.title == null ? Text.empty() : builder.title;
        if (builder.lines == null || builder.lines.isEmpty()) {
            this.lines = Collections.<Text>emptyList();
        } else {
            this.lines = Collections.unmodifiableList(new ArrayList<Text>(builder.lines));
        }
    }

    /**
     * Создаёт sidebar с заголовком и строками.
     */
    public static @NotNull Sidebar of(@NotNull Text title, @NotNull Text... lines) {
        Builder b = builder().title(title);
        if (lines != null) {
            b.lines(Arrays.asList(lines));
        }
        return b.build();
    }

    /**
     * Создаёт sidebar с заголовком и строками.
     */
    public static @NotNull Sidebar of(@NotNull Text title, @NotNull List<Text> lines) {
        return builder().title(title).lines(lines).build();
    }

    /**
     * Новый builder.
     */
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /**
     * Заголовок sidebar.
     */
    public @NotNull Text title() {
        return title;
    }

    /**
     * Строки sidebar (сверху вниз), неизменяемый список.
     */
    public @NotNull List<Text> lines() {
        return lines;
    }

    /**
     * Builder-копия текущей модели.
     */
    public @NotNull Builder toBuilder() {
        return builder().title(title).lines(lines);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Sidebar)) return false;
        Sidebar sidebar = (Sidebar) o;
        return Objects.equals(title, sidebar.title) && Objects.equals(lines, sidebar.lines);
    }

    @Override
    public int hashCode() {
        return Objects.hash(title, lines);
    }

    @Override
    public String toString() {
        return "Sidebar{title=" + title + ", lines=" + lines + '}';
    }

    /**
     * Builder для {@link Sidebar}.
     */
    public static final class Builder {
        private Text title = Text.empty();
        private List<Text> lines;

        private Builder() {
        }

        public @NotNull Builder title(@NotNull Text title) {
            this.title = Objects.requireNonNull(title, "title");
            return this;
        }

        public @NotNull Builder line(@NotNull Text line) {
            Objects.requireNonNull(line, "line");
            ensureLines();
            this.lines.add(line);
            return this;
        }

        public @NotNull Builder lines(@NotNull Collection<? extends Text> lines) {
            Objects.requireNonNull(lines, "lines");
            ensureLines();
            for (Text line : lines) {
                this.lines.add(Objects.requireNonNull(line, "line"));
            }
            return this;
        }

        public @NotNull Builder clearLines() {
            if (this.lines != null) {
                this.lines.clear();
            }
            return this;
        }

        public @NotNull Sidebar build() {
            return new Sidebar(this);
        }

        private void ensureLines() {
            if (this.lines == null) {
                this.lines = new ArrayList<Text>();
            }
        }
    }
}
