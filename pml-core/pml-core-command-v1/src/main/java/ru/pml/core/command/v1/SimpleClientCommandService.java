package ru.pml.core.command.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.ClientCommandService;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Реализация сервиса клиентских команд по умолчанию на базе {@link SimpleCommandService}.
 */
public final class SimpleClientCommandService implements ClientCommandService {

    private final CommandService delegate = new SimpleCommandService();

    @Override
    public void register(@NotNull CommandSpec command) {
        delegate.register(command);
    }

    @Override
    public boolean unregister(@NotNull String name) {
        return delegate.unregister(name);
    }

    @Override
    public @NotNull Collection<CommandSpec> commands() {
        return delegate.commands();
    }

    @Override
    public @NotNull Optional<CommandSpec> get(@NotNull String name) {
        return delegate.get(name);
    }

    @Override
    public boolean dispatch(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) {
        return delegate.dispatch(sender, label, args);
    }

    @Override
    public @NotNull List<String> suggest(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) {
        return delegate.suggest(sender, label, args);
    }
}
