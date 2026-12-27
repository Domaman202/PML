package ru.pml.api.text.v1;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Действие при клике по тексту. */
public final class ClickEvent {
    public enum Action {
        OPEN_URL,
        RUN_COMMAND,
        SUGGEST_COMMAND,
        COPY_TO_CLIPBOARD
    }

    private final Action action;
    private final String value;

    private ClickEvent(Action action, String value) {
        this.action = Objects.requireNonNull(action, "action");
        this.value = value == null ? "" : value;
    }

    public static @NotNull ClickEvent openUrl(@NotNull String url) { return new ClickEvent(Action.OPEN_URL, url); }
    public static @NotNull ClickEvent runCommand(@NotNull String command) { return new ClickEvent(Action.RUN_COMMAND, command); }
    public static @NotNull ClickEvent suggestCommand(@NotNull String command) { return new ClickEvent(Action.SUGGEST_COMMAND, command); }
    public static @NotNull ClickEvent copyToClipboard(@NotNull String text) { return new ClickEvent(Action.COPY_TO_CLIPBOARD, text); }

    public @NotNull Action action() { return action; }
    public @NotNull String value() { return value; }

    @Override public String toString() { return action + "(" + value + ")"; }
}
