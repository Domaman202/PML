package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Command registration/dispatch service.
 */
@Stable
public interface CommandService {

    static @NotNull CommandService of(@NotNull PlatformContext ctx) {
        return ctx.service(CommandService.class);
    }

    static @NotNull Optional<CommandService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(CommandService.class);
    }

    /** Registers a root command (replaces existing with same name). */
    void register(@NotNull CommandSpec command);

    /** Unregisters a root command by name/alias. */
    boolean unregister(@NotNull String name);

    /** @return registered root commands */
    @NotNull Collection<CommandSpec> commands();

    /** @return registered command by name/alias */
    @NotNull Optional<CommandSpec> get(@NotNull String name);

    /**
     * Dispatches a command.
     *
     * @param sender sender
     * @param label root label
     * @param args arguments (without label)
     * @return {@code true} if command was found/handled
     */
    boolean dispatch(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args);

    /**
     * Returns tab-completion suggestions.
     *
     * @param sender sender
     * @param label root label
     * @param args current args (including last token being completed; may be empty)
     * @return suggestions (never {@code null})
     */
    @NotNull List<String> suggest(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args);
}
