package ru.pml.api.command.v2;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.CommandArg;

import java.util.List;

/**
 * Фабрика typed-аргументов команд (v2).
 */
public final class Args {
    private Args() {}

    public static @NotNull CommandArg word(@NotNull String name) { return CommandArg.word(name); }
    public static @NotNull CommandArg string(@NotNull String name) { return CommandArg.string(name); }
    public static @NotNull CommandArg integer(@NotNull String name) { return CommandArg.integer(name); }
    public static @NotNull CommandArg decimal(@NotNull String name) { return CommandArg.decimal(name); }
    public static @NotNull CommandArg bool(@NotNull String name) { return CommandArg.bool(name); }
    public static @NotNull CommandArg player(@NotNull String name) { return CommandArg.player(name); }
    public static @NotNull CommandArg world(@NotNull String name) { return CommandArg.world(name); }
    public static @NotNull CommandArg greedy(@NotNull String name) { return CommandArg.greedyString(name); }
    public static @NotNull CommandArg choice(@NotNull String name, @NotNull List<String> choices) { return CommandArg.choice(name, choices); }
}
