package ru.pml.api.server.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.text.v1.Text;
import ru.pml.loader.api.PlatformContext;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Портируемый сервис сервера: консоль, онлайн-игроки и broadcast.
 */
@Stable
public interface ServerService {

    /**
     * Возвращает обязательный сервис сервера.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис сервера (никогда не {@code null})
     */
    static @NotNull ServerService of(@NotNull PlatformContext ctx) {
        return ctx.service(ServerService.class);
    }

    /**
     * Возвращает необязательный сервис сервера.
     *
     * @param ctx контекст платформы (не должен быть {@code null})
     * @return сервис сервера, если он зарегистрирован
     */
    static @NotNull Optional<ServerService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(ServerService.class);
    }

    /**
     * Консоль сервера как аудитория.
     */
    @NotNull
    Audience console();

    /**
     * Онлайн-игроки в виде аудиторий.
     */
    @NotNull
    Collection<? extends Audience> onlinePlayers();

    /**
     * Находит онлайн-игрока по имени (регистронезависимо, поведение определяется реализацией).
     */
    @NotNull
    Optional<Audience> player(@NotNull String name);

    /**
     * Находит онлайн-игрока по UUID.
     */
    @NotNull
    Optional<Audience> player(@NotNull UUID uuid);

    /**
     * Отправляет сообщение всем онлайн-игрокам и в консоль.
     */
    void broadcast(@NotNull Text message);

    /**
     * Отправляет простое текстовое сообщение всем онлайн-игрокам и в консоль.
     */
    void broadcast(@NotNull String message);

    /**
     * Количество онлайн-игроков.
     */
    int onlineCount();
}
