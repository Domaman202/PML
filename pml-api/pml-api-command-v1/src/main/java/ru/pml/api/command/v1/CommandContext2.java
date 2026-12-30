package ru.pml.api.command.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.command.v1.CommandContext;
import ru.pml.api.command.v1.CommandSender;
import ru.pml.api.server.v1.Audience;
import ru.pml.api.server.v1.PlayerAudience;
import ru.pml.api.server.v1.ServerService;
import ru.pml.api.text.v1.Text;
import ru.pml.api.world.v1.WorldService;
import ru.pml.loader.api.PlatformContext;

import ru.pml.api.permission.v1.PermissionContext;
import ru.pml.api.permission.v1.PermissionDecision;
import ru.pml.api.permission.v1.PermissionDefault;
import ru.pml.api.permission.v1.PermissionService;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Расширенный контекст команды (v2): typed args + удобный доступ к sender/world/server.
 */
public final class CommandContext2 implements CommandContext {
    private final PlatformContext platform;
    private final CommandContext delegate;

    private CommandContext2(PlatformContext platform, CommandContext delegate) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    public static @NotNull CommandContext2 of(@NotNull PlatformContext platform, @NotNull CommandContext delegate) {
        return new CommandContext2(platform, delegate);
    }

    public @NotNull PlatformContext platform() { return platform; }

    @Override public @NotNull CommandSender sender() { return delegate.sender(); }
    @Override public @NotNull String label() { return delegate.label(); }
    @Override public @NotNull List<String> path() { return delegate.path(); }
    @Override public @NotNull List<String> args() { return delegate.args(); }
    @Override public @NotNull String rawArgs() { return delegate.rawArgs(); }
    @Override public @NotNull Map<String, Object> parsed() { return delegate.parsed(); }
    @Override public @Nullable Object get(@NotNull String name) { return delegate.get(name); }

    /** Отправитель как игрок (если это игрок). */
    public @NotNull Optional<PlayerAudience> player() {
        Optional<ServerService> ss = platform.optionalService(ServerService.class);
        if (!ss.isPresent()) return Optional.empty();
        Object h = sender().nativeHandle();
        if (h != null) {
            for (Audience a : ss.get().onlinePlayers()) {
                if (a instanceof PlayerAudience && Objects.equals(a.handle(), h)) return Optional.of((PlayerAudience) a);
            }
        }
        return ss.get().player(sender().name()).filter(a -> a instanceof PlayerAudience).map(a -> (PlayerAudience) a);
    }

    /** Требует игрока-отправителя, иначе пишет ошибку и возвращает empty. */
    public @NotNull Optional<PlayerAudience> requirePlayerAudience() {
        Optional<PlayerAudience> p = player();
        if (!p.isPresent()) reply(Text.literal("Эта команда доступна только игроку."));
        return p;
    }

    public @NotNull Optional<ServerService> server() { return platform.optionalService(ServerService.class); }
    public @NotNull Optional<WorldService> world() { return platform.optionalService(WorldService.class); }

    /** PermissionContext для отправителя (с миром/игроком, если доступно). */
    public @NotNull PermissionContext permissionContext() {
        PermissionContext.Builder b = PermissionContext.builder(sender().nativeHandle() != null ? sender().nativeHandle() : sender())
                .playerName(sender().name());
        if (sender().uniqueId() != null) b.playerId(sender().uniqueId());
        player().flatMap(PlayerAudience::worldName).map(Object::toString).ifPresent(b::world);
        return b.build();
    }

    /** Проверка права через PermissionService с контекстом (мир/игрок). */
    public boolean hasPermission(@NotNull String node, @NotNull PermissionDefault def) {
        return platform.optionalService(PermissionService.class)
                .map(ps -> ps.check(permissionContext(), node, def))
                .orElseGet(() -> sender().hasPermission(node));
    }

    /** Результат проверки права (с причиной). */
    public @NotNull Optional<PermissionDecision> permissionDecision(@NotNull String node, @NotNull PermissionDefault def) {
        return platform.optionalService(PermissionService.class)
                .map(ps -> ps.resolve(permissionContext(), node, def));
    }
}
