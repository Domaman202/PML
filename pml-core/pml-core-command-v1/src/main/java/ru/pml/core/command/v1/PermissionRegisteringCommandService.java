package ru.pml.core.command.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.command.v1.CommandArg;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.command.v1.CommandService;
import ru.pml.api.command.v1.CommandSpec;
import ru.pml.api.permission.v1.PermissionService;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Делегирующий CommandService, регистрирующий permission-ноды команд/аргументов. */
public final class PermissionRegisteringCommandService implements CommandService {
    private final CommandService delegate;
    private final PermissionService permissions;

    public PermissionRegisteringCommandService(@NotNull CommandService delegate, @NotNull PermissionService permissions) {
        this.delegate = delegate;
        this.permissions = permissions;
    }

    @Override
    public void register(@NotNull CommandSpec command) {
        registerPermissions(permissions, command);
        delegate.register(command);
    }

    @Override public boolean unregister(@NotNull String name) { return delegate.unregister(name); }
    @Override public @NotNull Collection<CommandSpec> commands() { return delegate.commands(); }
    @Override public @NotNull Optional<CommandSpec> get(@NotNull String name) { return delegate.get(name); }
    @Override public boolean dispatch(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) { return delegate.dispatch(sender, label, args); }
    @Override public @NotNull List<String> suggest(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args) { return delegate.suggest(sender, label, args); }

    public static void registerPermissions(@NotNull PermissionService permissions, @NotNull CommandSpec spec) {
        if (permissions == null || spec == null) return;
        if (spec.permission() != null && !spec.permission().trim().isEmpty()) {
            permissions.register(spec.permission(), spec.permissionDefault(), spec.description());
        }
        for (Object o : spec.args()) {
            if (!(o instanceof CommandArg)) continue;
            CommandArg<?> arg = (CommandArg<?>) o;
            if (arg.permission() != null && !arg.permission().trim().isEmpty()) {
                String desc = (arg.description() == null || arg.description().trim().isEmpty())
                        ? ("Аргумент " + arg.name() + " команды " + spec.name())
                        : arg.description();
                permissions.register(arg.permission(), arg.permissionDefault(), desc);
            }
        }
        for (CommandSpec child : spec.children()) {
            registerPermissions(permissions, child);
        }
    }
}
