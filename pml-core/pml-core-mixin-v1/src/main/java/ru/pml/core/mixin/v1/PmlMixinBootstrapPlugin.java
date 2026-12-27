package ru.pml.core.mixin.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import ru.pml.loader.api.Logger;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Mixin plugin, который рано подхватывает mixin-конфиги PML-модов.
 *
 * <p>Использование: указать этот класс как {@code "plugin"} в bootstrap mixin config,
 * который загружается нативным mixin-loader'ом платформы.</p>
 */
public final class PmlMixinBootstrapPlugin implements IMixinConfigPlugin {

    private static final Logger LOG = new Logger() {
        @Override
        public void debug(@NotNull String message) {
            System.out.println("[PML mixin][DEBUG] " + message);
        }

        @Override
        public void info(@NotNull String message) {
            System.out.println("[PML mixin][INFO] " + message);
        }

        @Override
        public void warn(@NotNull String message) {
            System.err.println("[PML mixin][WARN] " + message);
        }

        @Override
        public void error(@NotNull String message, @Nullable Throwable cause) {
            System.err.println("[PML mixin][ERROR] " + message);
            if (cause != null) cause.printStackTrace(System.err);
        }
    };

    @Override
    public void onLoad(String mixinPackage) {
        try {
            File modsDir = defaultPmlModsDir();
            appendPmlModJarsToClasspath(modsDir);
            List<String> configs = MixinConfigRegistrar.discover(getClass().getClassLoader(), LOG, modsDir);
            if (configs.isEmpty()) {
                LOG.info("No PML mixin configs discovered");
                return;
            }
            int added = 0;
            for (String config : configs) {
                try {
                    Mixins.addConfiguration(config);
                    added++;
                    LOG.info("Registered PML mixin config: " + config);
                } catch (Throwable t) {
                    LOG.error("Failed to register PML mixin config: " + config, t);
                }
            }
            LOG.info("PML mixin bootstrap done: " + added + "/" + configs.size());
        } catch (Throwable t) {
            LOG.error("PML mixin bootstrap failed", t);
        }
    }

    private static void appendPmlModJarsToClasspath(@Nullable File pmlModsDir) {
        if (pmlModsDir == null || !pmlModsDir.isDirectory()) {
            return;
        }
        File[] jars = pmlModsDir.listFiles((d, name) -> name.endsWith(".jar") || name.endsWith(".zip"));
        if (jars == null) return;
        ClassLoader cl = PmlMixinBootstrapPlugin.class.getClassLoader();
        LOG.info("PML mixin plugin classloader: " + (cl == null ? "null" : cl.getClass().getName()));
        for (File jar : jars) {
            if (jar == null) continue;
            LOG.warn("Cannot add PML mod jar to classloader without reflection: " + jar.getName());
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return Collections.emptyList();
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    private static @Nullable File defaultPmlModsDir() {
        String value = System.getProperty("pml.pml-mods.dir", "pml-mods");
        if (value == null || value.trim().isEmpty()) return null;
        return new File(value);
    }
}
