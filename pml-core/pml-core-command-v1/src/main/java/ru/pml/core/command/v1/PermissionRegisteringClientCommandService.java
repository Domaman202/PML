package ru.pml.core.command.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.ClientCommandService;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.permission.v1.PermissionService;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Делегирующий ClientCommandService, регистрирующий permission-ноды команд/аргументов. */
public final class PermissionRegisteringClientCommandService implements ClientCommandService {
    private final ClientCommandService delegate;
    private final PermissionService permissions;

    public PermissionRegisteringClientCommandService(@NotNull ClientCommandService delegate, @NotNull PermissionService permissions) {
        this.delegate = delegate;
        this.permissions = permissions;
    }

    @Override
    public void register(@NotNull CommandSpec command) {
        PermissionRegisteringCommandService.registerPermissions(permissions, command);
        delegate.register(command);
    }

    @Override public boolean unregister(@NotNull String name) { return delegate.unregister(name); }
    @Override public @NotNull Collection<CommandSpec> commands() { return delegate.commands(); }
    @Override public @NotNull Optional<CommandSpec> get(@NotNull String name) { return delegate.get(name); }
    @Override public boolean dispatch(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) { return delegate.dispatch(sender, label, args); }
    @Override public @NotNull List<String> suggest(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) { return delegate.suggest(sender, label, args); }
}
