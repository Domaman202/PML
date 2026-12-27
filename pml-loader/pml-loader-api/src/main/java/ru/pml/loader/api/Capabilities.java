package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

/** Что платформа реально умеет. Мод обязан проверять флаги. */
@Stable
public final class Capabilities {

    private final boolean registerItems;
    private final boolean registerBlocks;
    private final boolean registerEntities;
    private final boolean registerRecipes;
    private final boolean clientRendering;
    private final boolean regionScheduler;
    private final boolean bytecodeTransform;
    private final boolean fluidTransfer;
    private final boolean soundPlayback;
    private final boolean particles;
    private final boolean entityAI;
    private final boolean dimensions;

    private Capabilities(Builder b) {
        this.registerItems = b.registerItems;
        this.registerBlocks = b.registerBlocks;
        this.registerEntities = b.registerEntities;
        this.registerRecipes = b.registerRecipes;
        this.clientRendering = b.clientRendering;
        this.regionScheduler = b.regionScheduler;
        this.bytecodeTransform = b.bytecodeTransform;
        this.fluidTransfer = b.fluidTransfer;
        this.soundPlayback = b.soundPlayback;
        this.particles = b.particles;
        this.entityAI = b.entityAI;
        this.dimensions = b.dimensions;
    }

    /** @return поддержка регистрации предметов */
    public boolean registerItems() {
        return registerItems;
    }

    /** @return поддержка регистрации блоков */
    public boolean registerBlocks() {
        return registerBlocks;
    }

    /** @return поддержка регистрации сущностей */
    public boolean registerEntities() {
        return registerEntities;
    }

    /** @return поддержка регистрации рецептов */
    public boolean registerRecipes() {
        return registerRecipes;
    }

    /** @return поддержка клиентского рендера */
    public boolean clientRendering() {
        return clientRendering;
    }

    /** @return поддержка region scheduler (Folia) */
    public boolean regionScheduler() {
        return regionScheduler;
    }

    /**
     * {@code true}, если байткод можно менять вообще: либо платформа имеет
     * нативный Mixin (Fabric/NeoForge/Forge 1.13+/Legacy Fabric), либо
     * владелец подключил опциональный Java-агент PML на плагиновой платформе.
     *
     * <p>Агент поднимает тот же SpongePowered Mixin, поэтому после успешного
     * бутстрепа {@code MixinService.of(ctx).supported()} тоже становится
     * {@code true} — разница лишь в том, кто инициализировал Mixin: платформа
     * или агент.</p>
     */
    public boolean bytecodeTransform() {
        return bytecodeTransform;
    }

    /** Платформа умеет перекачивать жидкости между хранилищами. */
    /** @return поддержка переноса жидкостей */
    public boolean fluidTransfer() {
        return fluidTransfer;
    }

    /** Есть сервис проигрывания звуков. */
    /** @return поддержка проигрывания звуков */
    public boolean soundPlayback() {
        return soundPlayback;
    }

    /** Есть сервис спавна частиц. */
    /** @return поддержка частиц */
    public boolean particles() {
        return particles;
    }

    /** Поддерживаются AI-цели и кастомные сущности. */
    /** @return поддержка AI/кастомных сущностей */
    public boolean entityAI() {
        return entityAI;
    }

    /** Платформа позволяет регистрировать новые измерения. */
    /** @return поддержка регистрации измерений */
    public boolean dimensions() {
        return dimensions;
    }

    /** @return capabilities без поддерживаемых фич (не {@code null}) */
    public static @NotNull Capabilities none() {
        return builder().build();
    }

    /** @return новый builder (не {@code null}) */
    public static @NotNull Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private boolean registerItems;
        private boolean registerBlocks;
        private boolean registerEntities;
        private boolean registerRecipes;
        private boolean clientRendering;
        private boolean regionScheduler;
        private boolean bytecodeTransform;
        private boolean fluidTransfer;
        private boolean soundPlayback;
        private boolean particles;
        private boolean entityAI;
        private boolean dimensions;

        /** @param value поддержка регистрации предметов
         * @return этот builder */
        public @NotNull Builder registerItems(boolean value) {
            this.registerItems = value;
            return this;
        }

        /** @param value поддержка регистрации блоков
         * @return этот builder */
        public @NotNull Builder registerBlocks(boolean value) {
            this.registerBlocks = value;
            return this;
        }

        /** @param value поддержка регистрации сущностей
         * @return этот builder */
        public @NotNull Builder registerEntities(boolean value) {
            this.registerEntities = value;
            return this;
        }

        /** @param value поддержка регистрации рецептов
         * @return этот builder */
        public @NotNull Builder registerRecipes(boolean value) {
            this.registerRecipes = value;
            return this;
        }

        /** @param value поддержка клиентского рендера
         * @return этот builder */
        public @NotNull Builder clientRendering(boolean value) {
            this.clientRendering = value;
            return this;
        }

        /** @param value поддержка region scheduler
         * @return этот builder */
        public @NotNull Builder regionScheduler(boolean value) {
            this.regionScheduler = value;
            return this;
        }

        /** @param value поддержка трансформации байткода
         * @return этот builder */
        public @NotNull Builder bytecodeTransform(boolean value) {
            this.bytecodeTransform = value;
            return this;
        }

        /** @param value поддержка переноса жидкостей
         * @return этот builder */
        public @NotNull Builder fluidTransfer(boolean value) {
            this.fluidTransfer = value;
            return this;
        }

        /** @param value поддержка звуков
         * @return этот builder */
        public @NotNull Builder soundPlayback(boolean value) {
            this.soundPlayback = value;
            return this;
        }

        /** @param value поддержка частиц
         * @return этот builder */
        public @NotNull Builder particles(boolean value) {
            this.particles = value;
            return this;
        }

        /** @param value поддержка AI сущностей
         * @return этот builder */
        public @NotNull Builder entityAI(boolean value) {
            this.entityAI = value;
            return this;
        }

        /** @param value поддержка измерений
         * @return этот builder */
        public @NotNull Builder dimensions(boolean value) {
            this.dimensions = value;
            return this;
        }

        /** @return immutable capabilities */
        public @NotNull Capabilities build() {
            return new Capabilities(this);
        }
    }
}
