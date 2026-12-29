package ru.pml.api.command.v2;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.CommandArg;

import java.util.List;

/**
 * Фабрика typed-аргументов команд (v2).
 */
public final class Args {
    private Args() {}

    public static @NotNull CommandArg<String> word(@NotNull String name) { return CommandArg.word(name); }
    public static @NotNull CommandArg<String> string(@NotNull String name) { return CommandArg.string(name); }
    public static @NotNull CommandArg<Integer> integer(@NotNull String name) { return CommandArg.integer(name); }
    public static @NotNull CommandArg<Long> longArg(@NotNull String name) { return CommandArg.longArg(name); }
    public static @NotNull CommandArg<Double> decimal(@NotNull String name) { return CommandArg.decimal(name); }
    public static @NotNull CommandArg<Boolean> bool(@NotNull String name) { return CommandArg.bool(name); }
    public static @NotNull CommandArg<java.util.UUID> uuid(@NotNull String name) { return CommandArg.uuid(name); }
    public static @NotNull CommandArg<String> player(@NotNull String name) { return CommandArg.player(name); }
    public static @NotNull CommandArg<String> world(@NotNull String name) { return CommandArg.world(name); }
    public static @NotNull CommandArg<String> resourceId(@NotNull String name) { return CommandArg.resourceId(name); }
    public static @NotNull CommandArg<String> position(@NotNull String name) { return CommandArg.position(name); }
    public static @NotNull CommandArg<ru.pml.api.command.v1.Position3> blockPos(@NotNull String name) { return CommandArg.blockPos(name); }
    public static @NotNull CommandArg<ru.pml.api.command.v1.Position3> vec3(@NotNull String name) { return CommandArg.vec3(name); }
    public static @NotNull CommandArg<ru.pml.api.command.v1.DurationValue> duration(@NotNull String name) { return CommandArg.duration(name); }
    public static @NotNull CommandArg<Integer> intRange(@NotNull String name, int min, int max) { return CommandArg.intRange(name, min, max); }
    public static @NotNull CommandArg<Double> doubleRange(@NotNull String name, double min, double max) { return CommandArg.doubleRange(name, min, max); }
    public static @NotNull CommandArg<ru.pml.api.command.v1.OfflinePlayerRef> offlinePlayer(@NotNull String name) { return CommandArg.offlinePlayer(name); }
    public static @NotNull CommandArg<String> enumArg(@NotNull String name, @NotNull Class<? extends Enum<?>> enumClass) { return CommandArg.enumArg(name, enumClass); }
    public static @NotNull CommandArg<String> greedy(@NotNull String name) { return CommandArg.greedyString(name); }
    public static @NotNull CommandArg<String> choice(@NotNull String name, @NotNull List<String> choices) { return CommandArg.choice(name, choices); }
}
