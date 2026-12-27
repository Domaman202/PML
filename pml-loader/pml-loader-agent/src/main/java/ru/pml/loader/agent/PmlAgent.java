package ru.pml.loader.agent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import ru.pml.core.mixin.v1.MixinConfigRegistrar;
import ru.pml.core.mixin.v1.MixinDiscoveryResult;
import ru.pml.loader.api.Logger;

import java.io.File;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.List;
import java.util.jar.JarFile;

/**
 * Опциональный агент: поднимает настоящий SpongePowered Mixin и регистрирует
 * mixin-конфиги из {@code pml.mod.json}.
 */
public final class PmlAgent {

    private static final Logger LOG = new AgentLogger();
    private static volatile Instrumentation instrumentation;
    private static volatile boolean started;

    private PmlAgent() {
    }

    /**
     * Premain entrypoint.
     */
    public static void premain(@Nullable String args, @Nullable Instrumentation inst) {
        start(args, inst);
    }

    /**
     * Agentmain entrypoint.
     */
    public static void agentmain(@Nullable String args, @Nullable Instrumentation inst) {
        start(args, inst);
    }

    /**
     * Программная инициализация (без self-attach/reflection). Требует, чтобы Instrumentation
     * уже была передана агентом.
     */
    public static synchronized void initIfNeeded() {
        if (started) {
            return;
        }
        start(null, instrumentation);
    }

    private static void start(@Nullable String args, @Nullable Instrumentation inst) {
        if (started) {
            return;
        }
        instrumentation = inst;
        if (args != null && !args.trim().isEmpty()) {
            LOG.debug("agent args: " + args);
        }
        ClassLoader loader = PmlAgent.class.getClassLoader();
        appendPmlModsToSystemClassLoader(inst, LOG);

        MixinAgentResult boot = MixinAgentBootstrap.bootstrap(loader);
        if (!boot.ok()) {
            LOG.error("Mixin bootstrap failed: " + boot.detail(), null);
            return;
        }
        LOG.info("Mixin bootstrapped via MixinBootstrap (" + boot.detail() + ")");

        List<String> configs = MixinConfigRegistrar.discover(loader, LOG);
        MixinDiscoveryResult discovery = MixinAgentBootstrap.register(configs, LOG);
        LOG.info("mixin configs: " + discovery);
        gotoPhaseDefault();
        ensureActiveTransformer(LOG);
        installMixinTransformer(inst, LOG);
        started = true;
    }

    private static void ensureActiveTransformer(@NotNull Logger log) {
        try {
            MixinEnvironment env = MixinEnvironment.getCurrentEnvironment();
            if (env == null) {
                log.warn("PML: Mixin environment is null; transformer not ensured");
                return;
            }
            Object existing = env.getActiveTransformer();
            if (existing != null) {
                log.info("PML: Mixin active transformer already present: " + existing.getClass().getName());
            } else {
                log.warn("PML: No active Mixin transformer present and cannot create one without reflection");
            }
        } catch (Throwable t) {
            log.warn("PML: failed to ensure active transformer: " + t);
        }
    }

    private static void installMixinTransformer(@Nullable Instrumentation inst, @NotNull Logger log) {
        if (inst == null) {
            log.warn("No Instrumentation available; mixin transformer not installed (configs may not apply)");
            return;
        }
        try {
            ClassFileTransformer cft = new ClassFileTransformer() {
                @Override
                public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                        ProtectionDomain protectionDomain, byte[] classfileBuffer) {
                    if (className == null || classfileBuffer == null) return null;
                    try {
                        MixinEnvironment env = MixinEnvironment.getCurrentEnvironment();
                        if (env == null) return null;
                        Object t = env.getActiveTransformer();
                        if (!(t instanceof IMixinTransformer)) return null;
                        IMixinTransformer transformer = (IMixinTransformer) t;
                        String dot = className.replace('/', '.');
                        byte[] out = transformer.transformClassBytes(dot, dot, classfileBuffer);
                        if (out != null && out.length > 0) return out;
                        return null;
                    } catch (Throwable t) {
                        return null;
                    }
                }
            };
            inst.addTransformer(cft, false);
            log.info("PML: Mixin ClassFileTransformer installed");
        } catch (Throwable t) {
            log.warn("PML: failed to install Mixin transformer: " + t);
        }
    }

    private static void gotoPhaseDefault() {
        // No-reflection mode: phase transition requires non-public Mixin API access.
        LOG.info("PML: skipping explicit Mixin phase transition (no-reflection mode)");
    }

    private static void appendPmlModsToSystemClassLoader(@Nullable Instrumentation inst, @NotNull Logger log) {
        if (inst == null) {
            return;
        }
        File dir = new File(System.getProperty("pml.pml-mods.dir", "pml-mods"));
        if (!dir.isDirectory()) {
            return;
        }
        File[] jars = dir.listFiles((d, name) -> name.endsWith(".jar") || name.endsWith(".zip"));
        if (jars == null) return;
        for (File jar : jars) {
            try {
                inst.appendToSystemClassLoaderSearch(new JarFile(jar));
                log.info("PML: appended pml-mod jar to system classloader: " + jar.getName());
            } catch (Throwable t) {
                log.warn("PML: failed to append pml-mod jar " + jar.getName() + ": " + t);
            }
        }
    }

    /** На случай, когда адаптеру нужна Instrumentation для retransformation. */
    public static @Nullable Instrumentation instrumentation() {
        return instrumentation;
    }
}
