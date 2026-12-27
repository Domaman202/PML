package ru.pml.loader.agent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.core.mixin.v1.MixinConfigRegistrar;
import ru.pml.core.mixin.v1.MixinDiscoveryResult;
import ru.pml.loader.api.Logger;

import java.io.File;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.security.ProtectionDomain;
import java.util.List;
import java.util.jar.JarFile;

/**
 * Опциональный агент: поднимает настоящий SpongePowered Mixin и регистрирует
 * mixin-конфиги из {@code pml.mod.json}.
 *
 * <p>Можно использовать как {@code -javaagent:pml-agent.jar} или вызвать
 * {@link #initIfNeeded()} программно (self-attach / Unsafe fallback), чтобы
 * обойтись без явного javaagent-флага.</p>
 */
public final class PmlAgent {

    private static final Logger LOG = new AgentLogger();
    private static volatile Instrumentation instrumentation;
    private static volatile boolean started;

    private PmlAgent() {
    }

    /**
     * Premain entrypoint.
     *
     * @param args аргументы агента
     * @param inst instrumentation
     */
    public static void premain(@Nullable String args, @Nullable Instrumentation inst) {
        start(args, inst);
    }

    /**
     * Agentmain entrypoint.
     *
     * @param args аргументы агента
     * @param inst instrumentation
     */
    public static void agentmain(@Nullable String args, @Nullable Instrumentation inst) {
        start(args, inst);
    }

    /**
     * Программная инициализация без -javaagent (пытается получить Instrumentation
     * через self-attach).
     */
    public static synchronized void initIfNeeded() {
        if (started) {
            return;
        }
        Instrumentation inst = instrumentation;
        if (inst == null) {
            inst = tryGetInstrumentationBySelfAttach();
        }
        if (inst == null) {
            inst = tryGetInstrumentationByUnsafe();
        }
        start(null, inst);
    }

    private static @Nullable String detectAgentJarPath() {
        try {
            java.net.URL loc = PmlAgent.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc != null) {
                File f = new File(loc.toURI());
                if (f.isFile() && f.getName().endsWith(".jar")) return f.getAbsolutePath();
            }
        } catch (Throwable ignored) {
        }
        return null;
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
        installMixinTransformer(inst, LOG);

        List<String> configs = MixinConfigRegistrar.discover(loader, LOG);
        MixinDiscoveryResult discovery = MixinAgentBootstrap.register(configs, LOG);
        LOG.info("mixin configs: " + discovery);
        started = true;
    }

    private static void installMixinTransformer(@Nullable Instrumentation inst, @NotNull Logger log) {
        if (inst == null) {
            log.warn("No Instrumentation available; mixin transformer not installed (configs may not apply)");
            return;
        }
        try {
            final Class<?> envClass = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment");
            final Method getCurrent = envClass.getMethod("getCurrentEnvironment");
            final Method getTransformer = envClass.getMethod("getActiveTransformer");
            ClassFileTransformer cft = new ClassFileTransformer() {
                volatile Object transformer;
                volatile Method transformMethod;
                volatile boolean warned;

                @Override
                public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                        ProtectionDomain protectionDomain, byte[] classfileBuffer) {
                    if (className == null || classfileBuffer == null) return null;
                    try {
                        if (transformer == null) {
                            Object env = getCurrent.invoke(null);
                            Object t = getTransformer.invoke(env);
                            if (t == null) return null;
                            transformer = t;
                            transformMethod = t.getClass().getMethod("transformClassBytes", String.class, String.class, byte[].class);
                            System.out.println("[PML agent][INFO] PML: Mixin transformer resolved lazily");
                        }
                        String dot = className.replace('/', '.');
                        Object out = transformMethod.invoke(transformer, dot, dot, classfileBuffer);
                        if (out instanceof byte[]) {
                            byte[] bytes = (byte[]) out;
                            if (bytes.length > 0) return bytes;
                        }
                        return null;
                    } catch (Throwable t) {
                        if (!warned) {
                            warned = true;
                            System.err.println("[PML agent][WARN] Mixin transform error: " + t);
                        }
                        return null;
                    }
                }
            };
            inst.addTransformer(cft, false);
            log.info("PML: Mixin ClassFileTransformer installed (lazy)");
        } catch (Throwable t) {
            log.warn("PML: failed to install Mixin transformer: " + t);
        }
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

    private static @Nullable Instrumentation tryGetInstrumentationBySelfAttach() {
        try {
            // Requires jdk.attach and may need -Djdk.attach.allowAttachSelf=true on some JVMs.
            Class<?> vmClass = Class.forName("com.sun.tools.attach.VirtualMachine");
            String pid = String.valueOf(java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0]);
            Method attach = vmClass.getMethod("attach", String.class);
            Object vm = attach.invoke(null, pid);
            try {
                // Self-attach does not magically give Instrumentation object; it can load an agent jar.
                // If agent jar path is known, load it.
                String jar = System.getProperty("pml.agent.jar", "");
                if (jar == null || jar.trim().isEmpty()) {
                    jar = detectAgentJarPath();
                }
                if (jar != null && !jar.trim().isEmpty()) {
                    Method loadAgent = vmClass.getMethod("loadAgent", String.class);
                    loadAgent.invoke(vm, jar);
                    LOG.info("PML: requested self-attach loadAgent(" + jar + ")");
                } else {
                    LOG.warn("PML: cannot self-attach: agent jar path not found (set -Dpml.agent.jar=...)");
                }
            } finally {
                vmClass.getMethod("detach").invoke(vm);
            }
        } catch (Throwable t) {
            LOG.warn("PML: self-attach failed: " + t);
        }
        return instrumentation; // set by agentmain if self-attach loaded this jar as agent
    }

    private static @Nullable Instrumentation tryGetInstrumentationByUnsafe() {
        try {
            // Best-effort Unsafe probe: find InstrumentationImpl instance via class statics.
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            java.lang.reflect.Field f = unsafeClass.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            Object unsafe = f.get(null);
            // No portable field to read; keep as explicit fallback point.
            if (unsafe != null) {
                LOG.warn("PML: Unsafe available but portable Instrumentation extraction is not implemented; use -javaagent or self-attach with pml.agent.jar");
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** На случай, когда адаптеру нужна Instrumentation для retransformation. */
    public static @Nullable Instrumentation instrumentation() {
        return instrumentation;
    }
}
