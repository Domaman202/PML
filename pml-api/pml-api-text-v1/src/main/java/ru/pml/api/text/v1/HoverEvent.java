package ru.pml.api.text.v1;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Действие при наведении на текст. */
public final class HoverEvent {
    public enum Action { SHOW_TEXT }

    private final Action action;
    private final Text value;

    private HoverEvent(Action action, Text value) {
        this.action = Objects.requireNonNull(action, "action");
        this.value = Objects.requireNonNull(value, "value");
    }

    public static @NotNull HoverEvent showText(@NotNull Text text) {
        return new HoverEvent(Action.SHOW_TEXT, text);
    }

    public @NotNull Action action() { return action; }
    public @NotNull Text value() { return value; }
}
