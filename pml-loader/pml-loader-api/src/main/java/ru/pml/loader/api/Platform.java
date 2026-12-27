package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.api.base.Stable;

import java.util.Locale;

/** Идентификатор платформы вместо сравнения строк из {@code platform()}. */
@Stable
public enum Platform {

    /** Fabric. */
    FABRIC,
    /** Legacy Fabric. */
    LEGACY_FABRIC,
    /** Forge. */
    FORGE,
    /** NeoForge. */
    NEOFORGE,
    /** Bukkit. */
    BUKKIT,
    /** Paper. */
    PAPER,
    /** Folia. */
    FOLIA,
    /** Неизвестная/неподдерживаемая платформа. */
    UNKNOWN;

    /** Принимает и алиасы вроде {@code spigot} / {@code craftbukkit}. */
    public static @NotNull Platform from(@Nullable String id) {
        if (id == null) {
            return UNKNOWN;
        }
        String value = id.trim().toLowerCase(Locale.ROOT);
        if ("spigot".equals(value) || "craftbukkit".equals(value)) {
            return BUKKIT;
        }
        if ("legacyfabric".equals(value)) {
            return LEGACY_FABRIC;
        }
        for (Platform candidate : values()) {
            if (candidate.name().equalsIgnoreCase(value)) {
                return candidate;
            }
        }
        return UNKNOWN;
    }

    /** Модинг-платформа (есть реестр контента и, как правило, Mixin). */
    public boolean isModding() {
        return this == FABRIC || this == LEGACY_FABRIC || this == FORGE || this == NEOFORGE;
    }

    /**
     * Плагиновая платформа (серверная ветка Bukkit/Paper/Folia).
     *
     * <p>Не путать с {@link Side#isServer()}: для Fabric/Forge на выделенном
     * сервере этот метод возвращает {@code false}. Для проверки «серверная
     * сторона» используйте {@code ctx.side().isServer()}.</p>
     */
    public boolean isPluginPlatform() {
        return this == BUKKIT || this == PAPER || this == FOLIA;
    }

    /** Плагиновая платформа (серверная ветка). См. {@link #isPluginPlatform()}. */
    public boolean isServer() {
        return isPluginPlatform();
    }
}
