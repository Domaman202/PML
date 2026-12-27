package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import ru.pml.loader.api.meta.ModMetadata;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Мод вместе с его метаданными.
 *
 * <p>Один мод может объявлять несколько entrypoints (main + client/server), но
 * остаётся одним контейнером с одним ID — иначе резолвер видит «дубликат».</p>
 */
public final class ModContainer {

    private final @NotNull ModMetadata metadata;
    private final @NotNull List<UniversalMod> mods;

    /**
     * Создаёт контейнер для одного entrypoint.
     *
     * @param metadata метаданные мода (не {@code null})
     * @param mod entrypoint (не {@code null})
     */
    public ModContainer(@NotNull ModMetadata metadata, @NotNull UniversalMod mod) {
        this(metadata, Collections.singletonList(mod));
    }

    /**
     * Создаёт контейнер для одного или нескольких entrypoint-ов.
     *
     * @param metadata метаданные мода (не {@code null})
     * @param mods список entrypoint-ов (не {@code null}, не пустой)
     * @throws IllegalArgumentException если аргументы невалидны
     */
    public ModContainer(@NotNull ModMetadata metadata, @NotNull List<UniversalMod> mods) {
        if (metadata == null) {
            throw new IllegalArgumentException("Mod metadata is required");
        }
        if (mods == null || mods.isEmpty()) {
            throw new IllegalArgumentException("At least one mod entrypoint is required");
        }
        this.metadata = metadata;
        this.mods = Collections.unmodifiableList(new ArrayList<UniversalMod>(mods));
    }

    /**
     * @return метаданные мода (не {@code null})
     */
    public @NotNull ModMetadata metadata() {
        return metadata;
    }

    /** Первый entrypoint — для обратной совместимости с одиночными модами. */
    public @NotNull UniversalMod mod() {
        return mods.get(0);
    }

    /** Все entrypoints, которые нужно проинициализировать. */
    public @NotNull List<UniversalMod> mods() {
        return mods;
    }
}
