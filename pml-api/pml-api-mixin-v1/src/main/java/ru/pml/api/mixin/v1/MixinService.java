package ru.pml.api.mixin.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Experimental;
import ru.pml.loader.api.PlatformContext;

import java.util.Optional;

/**
 * Экспериментальный доступ к bytecode-трансформациям через SpongePowered Mixin.
 * {@link #supported()} {@code true}, когда Mixin инициализирован: нативно
 * (Fabric/NeoForge/Forge 1.13+/Legacy Fabric) или через опциональный агент
 * PML.
 */
@Experimental(since = "0.1.0")
public interface MixinService {

    /**
     * Получает обязательный сервис.
     *
     * @param ctx контекст платформы (не {@code null})
     * @return сервис (не {@code null})
     */
    static @NotNull MixinService of(@NotNull PlatformContext ctx) {
        return ctx.service(MixinService.class);
    }

    /** Сервиса может не быть на этой платформе. */
    static @NotNull Optional<MixinService> optional(@NotNull PlatformContext ctx) {
        return ctx.optionalService(MixinService.class);
    }

    /**
     * @return {@code true}, если mixin-подсистема доступна
     */
    boolean supported();

    /** Перевести универсальное имя класса в имя конкретной версии Minecraft. */
    @NotNull
    String mapClassName(@NotNull String universalName);

    /**
     * Регистрирует спецификацию mixin.
     *
     * @param spec спецификация (не {@code null})
     */
    void register(@NotNull MixinSpec spec);
}
