package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.loader.api.PlatformContext;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Сервис регистрации/диспетчеризации клиентских команд.
 *
 * <p>Команды, зарегистрированные здесь, предназначены для клиентского диспетчера команд
 * (например, Fabric client commands).</p>
 */
@Stable
public interface ClientCommandService {

    static @NotNull ClientCommandService of(@NotNull PlatformContext ctx) {
        return ctx.service(ClientCommandService.class);
    }

    static @NotNull Optional<ClientCommandService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(ClientCommandService.class);
    }

    /** Регистрирует корневую клиентскую команду (заменяет существующую с тем же именем). */
    void register(@NotNull CommandSpec command);

    /** Снимает регистрацию корневой клиентской команды по имени/алиасу. */
    boolean unregister(@NotNull String name);

    /** @return зарегистрированные корневые клиентские команды */
    @NotNull Collection<CommandSpec> commands();

    /** @return зарегистрированная клиентская команда по имени/алиасу */
    @NotNull Optional<CommandSpec> get(@NotNull String name);

    /**
     * Диспетчеризует клиентскую команду.
     */
    boolean dispatch(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args);

    /**
     * Возвращает варианты автодополнения для клиентских команд.
     */
    @NotNull List<String> suggest(@NotNull CommandSender sender, @NotNull String label, @NotNull List<String> args);

    /**
     * Добавляет/заменяет дочернюю подкоманду у существующей корневой клиентской команды.
     */
    default boolean registerSubcommand(@NotNull String rootName, @NotNull CommandSpec child) {
        Optional<CommandSpec> rootOpt = get(rootName);
        if (!rootOpt.isPresent()) return false;
        CommandSpec root = rootOpt.get();
        CommandSpec.Builder b = CommandSpec.builder(root.name())
                .description(root.description())
                .permission(root.permission(), root.permissionDefault())
                .hidden(root.hidden())
                .async(root.async());
        if (root.playerOnly()) b.playerOnly();
        if (root.consoleOnly()) b.consoleOnly();
        for (String alias : root.aliases()) b.aliases(alias);
        for (CommandArg arg : root.args()) b.arg(arg);
        if (root.handler() != null) b.executes(root.handler());
        boolean replaced = false;
        for (CommandSpec existing : root.children()) {
            if (existing.matches(child.name())) {
                b.then(child);
                replaced = true;
            } else {
                b.then(existing);
            }
        }
        if (!replaced) b.then(child);
        register(b.build());
        return true;
    }
}
