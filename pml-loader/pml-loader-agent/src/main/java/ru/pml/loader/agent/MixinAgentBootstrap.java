package ru.pml.loader.agent;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.Mixins;
import ru.pml.core.mixin.v1.MixinDiscoveryResult;
import ru.pml.loader.api.Logger;

import java.util.List;

/**
 * Поднимает SpongePowered Mixin и регистрирует конфиги из {@code pml.mod.json}
 * прямыми вызовами — через {@code MixinBootstrap.init()} и
 * {@code Mixins.addConfiguration(String)}.
 */
public final class MixinAgentBootstrap {

    private static final String DISABLE_PROPERTY = "pml.agent.mixin.bootstrapDisabled";

    private MixinAgentBootstrap() {
    }

    private static void gotoPhaseDefault() {
        try {
            Class<?> env = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment");
            Object phaseDefault = env.getField("DEFAULT_PHASE").get(null);
            if (phaseDefault == null) {
                // fallback to enum constant
                @SuppressWarnings({"unchecked","rawtypes"})
                Class<? extends Enum> phaseEnum = (Class<? extends Enum>) Class.forName("org.spongepowered.asm.mixin.MixinEnvironment$Phase");
                phaseDefault = Enum.valueOf(phaseEnum, "DEFAULT");
            }
            env.getMethod("gotoPhase", Class.forName("org.spongepowered.asm.mixin.MixinEnvironment$Phase")).invoke(null, phaseDefault);
        } catch (Throwable ignored) {
            // best-effort
        }
    }

    /**
     * Инициализирует Mixin.
     *
     * @param loader classloader (не используется напрямую, но оставлен для симметрии API)
     * @return результат bootstrap
     */
    public static @NotNull MixinAgentResult bootstrap(@NotNull ClassLoader loader) {
        if (Boolean.getBoolean(DISABLE_PROPERTY)) {
            return new MixinAgentResult(false, "bootstrap disabled by -D" + DISABLE_PROPERTY);
        }
        System.setProperty("mixin.env.disableRefMap", "true");
        System.setProperty("mixin.env.remapRefMap", "false");
        try {
            // Если платформа уже подняла Mixin (Fabric/Forge и т.п.), init() не нужен.
            Class.forName("org.spongepowered.asm.mixin.Mixins");
            try {
                MixinBootstrap.init();
                try { MixinBootstrap.getPlatform().prepare(null); } catch (Throwable ignored) {}
                try { MixinBootstrap.getPlatform().inject(); } catch (Throwable ignored) {}
                return new MixinAgentResult(true, "initialized");
            } catch (Throwable already) {
                // Уже инициализировано/нет сервиса bootstrap — но класс Mixins доступен, можно регистрировать.
                return new MixinAgentResult(true, "mixin runtime present, init skipped: " + already);
            }
        } catch (Throwable error) {
            Throwable cause = error.getCause() == null ? error : error.getCause();
            return new MixinAgentResult(false, cause.toString());
        }
    }

    /** Регистрирует все найденные конфиги через публичный API Mixin. */
    public static @NotNull MixinDiscoveryResult register(@NotNull List<String> configs, @NotNull Logger log) {
        if (configs.isEmpty()) {
            return new MixinDiscoveryResult(MixinDiscoveryResult.Status.NO_CONFIGS, 0, 0, null);
        }
        int added = 0;
        for (String name : configs) {
            try {
                Mixins.addConfiguration(name);
                added++;
                log.info("PML: registered mixin config " + name + " via Mixins.addConfiguration");
            } catch (Throwable error) {
                log.warn("PML: Mixins.addConfiguration failed for " + name + ": " + error);
            }
        }
        MixinDiscoveryResult.Status status = added == configs.size()
                ? MixinDiscoveryResult.Status.REGISTERED
                : added > 0 ? MixinDiscoveryResult.Status.PARTIAL
                : MixinDiscoveryResult.Status.FAILED;
        return new MixinDiscoveryResult(status, added, configs.size(), null);
    }
}
