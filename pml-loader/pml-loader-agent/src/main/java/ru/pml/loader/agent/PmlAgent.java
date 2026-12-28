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
    private static volatile boolean selfAttachTriggered;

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
            inst = tryGetInstrumentationByUnsafe();
        }
        if (inst == null && !selfAttachTriggered) {
            inst = tryGetInstrumentationBySelfAttach();
        }
        // If self-attach was triggered, agentmain in the (possibly different) agent-jar classloader
        // will run start(). Avoid double bootstrap in this classloader.
        if (selfAttachTriggered && inst == null) {
            LOG.info("PML: self-attach agent load requested; waiting for agentmain bootstrap");
            return;
        }
        start(null, inst);
    }

    private static @Nullable String detectAgentJarPath() {
        // 1) Explicit property
        try {
            String prop = System.getProperty("pml.agent.jar", "");
            if (prop != null && !prop.trim().isEmpty()) {
                File f = new File(prop.trim());
                if (f.isFile()) return f.getAbsolutePath();
            }
        } catch (Throwable ignored) {
        }
        // 2) Jar containing this class (works when agent is loaded as its own jar)
        try {
            java.net.URL loc = PmlAgent.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc != null) {
                File f = new File(loc.toURI());
                if (f.isFile() && f.getName().endsWith(".jar") && f.getName().startsWith("pml-loader-agent")) {
                    return f.getAbsolutePath();
                }
            }
        } catch (Throwable ignored) {
        }
        // 3) Common locations (Folia/Paper server root, plugins, libs)
        String[] dirs = new String[] {".", "plugins", "libs", "mods"};
        for (int i = 0; i < dirs.length; i++) {
            File dir = new File(dirs[i]);
            File[] jars = dir.listFiles((d, name) -> name.startsWith("pml-loader-agent") && name.endsWith(".jar"));
            if (jars == null) continue;
            // Prefer non-plain/non-sources jar; pick the shortest name as a heuristic.
            File best = null;
            for (File jar : jars) {
                String n = jar.getName();
                if (n.contains("-sources") || n.contains("-javadoc")) continue;
                if (best == null || n.length() < best.getName().length()) best = jar;
            }
            if (best != null && best.isFile()) return best.getAbsolutePath();
        }
        // 4) Fallback to code-source jar even if name doesn't match (may be plugin jar with Agent-Class manifest)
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

        List<String> configs = new java.util.ArrayList<String>(MixinConfigRegistrar.discover(loader, LOG));
        if (PmlAgent.class.getClassLoader().getResource("pml-builtin.mixins.json") != null && !configs.contains("pml-builtin.mixins.json")) {
            configs.add(0, "pml-builtin.mixins.json");
            LOG.info("PML: added builtin mixin config pml-builtin.mixins.json");
        }
        MixinDiscoveryResult discovery = MixinAgentBootstrap.register(configs, LOG);
        LOG.info("mixin configs: " + discovery);
        gotoPhaseDefault();
        ensureActiveTransformer(LOG);
        installMixinTransformer(inst, LOG);
        started = true;
    }

    private static void ensureActiveTransformer(@NotNull Logger log) {
        try {
            Class<?> envClass = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment");
            Method getCurrent = envClass.getMethod("getCurrentEnvironment");
            Object env = getCurrent.invoke(null);
            Method getTransformer = env.getClass().getMethod("getActiveTransformer");
            Object existing = getTransformer.invoke(env);
            if (existing != null) {
                log.info("PML: Mixin active transformer already present: " + existing.getClass().getName());
                return;
            }
            Class<?> transformerClass = Class.forName("org.spongepowered.asm.mixin.transformer.MixinTransformer");
            java.lang.reflect.Constructor<?> ctor = transformerClass.getDeclaredConstructor();
            ctor.setAccessible(true);
            Object transformer = ctor.newInstance();
            Class<?> iMixinTransformer = Class.forName("org.spongepowered.asm.mixin.transformer.IMixinTransformer");
            Method setTransformer = env.getClass().getMethod("setActiveTransformer", iMixinTransformer);
            setTransformer.invoke(env, transformer);
            log.info("PML: created and set active MixinTransformer");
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
                            Method m;
                            try {
                                m = Class.forName("org.spongepowered.asm.mixin.transformer.IMixinTransformer")
                                        .getMethod("transformClassBytes", String.class, String.class, byte[].class);
                            } catch (Throwable ex) {
                                m = t.getClass().getMethod("transformClassBytes", String.class, String.class, byte[].class);
                                m.setAccessible(true);
                            }
                            transformMethod = m;
                            ru.pml.loader.api.Logger.get("PML").info("[PML agent][INFO] PML: Mixin transformer resolved lazily");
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
                            ru.pml.loader.api.Logger.get("PML").warn("[PML agent][WARN] Mixin transform error: " + t);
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

    private static void gotoPhaseDefault() {
        try {
            Class<?> env = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment");
            Class<?> phaseClass = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment$Phase");
            Object phaseDefault = phaseClass.getField("DEFAULT").get(null);
            Method gotoMethod = env.getDeclaredMethod("gotoPhase", phaseClass);
            gotoMethod.setAccessible(true);
            gotoMethod.invoke(null, phaseDefault);
            LOG.info("PML: Mixin phase -> DEFAULT");
        } catch (Throwable t) {
            LOG.warn("PML: failed to goto DEFAULT phase: " + t);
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
                    selfAttachTriggered = true;
                    LOG.info("PML: requested self-attach loadAgent(" + jar + ")");
                } else {
                    LOG.warn("PML: cannot self-attach: agent jar path not found (set -Dpml.agent.jar=...)");
                }
            } finally {
                vmClass.getMethod("detach").invoke(vm);
            }
        } catch (Throwable t) {
            LOG.warn("PML: self-attach failed: " + rootMessage(t));
        }
        return instrumentation; // set by agentmain if self-attach loaded this jar as agent
    }

    private static @Nullable Instrumentation tryGetInstrumentationByUnsafe() {
        try {
            // Unsafe-based path: get trusted IMPL_LOOKUP, then use it to perform self-attach
            // (bypasses normal access checks). This avoids requiring -javaagent flag.
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            java.lang.reflect.Field theUnsafeField = unsafeClass.getDeclaredField("theUnsafe");
            theUnsafeField.setAccessible(true);
            Object unsafe = theUnsafeField.get(null);
            if (unsafe == null) {
                return null;
            }

            // Obtain IMPL_LOOKUP via Unsafe static field access.
            Class<?> lookupClass = Class.forName("java.lang.invoke.MethodHandles$Lookup");
            java.lang.reflect.Field implLookupField = lookupClass.getDeclaredField("IMPL_LOOKUP");
            Method staticFieldBase = unsafeClass.getMethod("staticFieldBase", java.lang.reflect.Field.class);
            Method staticFieldOffset = unsafeClass.getMethod("staticFieldOffset", java.lang.reflect.Field.class);
            Method getObject = unsafeClass.getMethod("getObject", Object.class, long.class);
            Object base = staticFieldBase.invoke(unsafe, implLookupField);
            long offset = (Long) staticFieldOffset.invoke(unsafe, implLookupField);
            Object implLookup = getObject.invoke(unsafe, base, offset);
            if (implLookup == null) {
                LOG.warn("PML: Unsafe IMPL_LOOKUP unavailable");
                return null;
            }

            // Use IMPL_LOOKUP to call VirtualMachine.attach(String) and loadAgent(String)
            // (equivalent to self-attach) without relying on public module openness.
            Class<?> vmClass = Class.forName("com.sun.tools.attach.VirtualMachine");
            Method lookupFindStatic = lookupClass.getMethod("findStatic", Class.class, String.class, Class.forName("java.lang.invoke.MethodType"));
            Method lookupFindVirtual = lookupClass.getMethod("findVirtual", Class.class, String.class, Class.forName("java.lang.invoke.MethodType"));
            Class<?> methodTypeClass = Class.forName("java.lang.invoke.MethodType");
            Method methodType2 = methodTypeClass.getMethod("methodType", Class.class, Class.class);
            Method methodType1 = methodTypeClass.getMethod("methodType", Class.class);

            Object attachType = methodType2.invoke(null, vmClass, String.class);
            Object attachMh = lookupFindStatic.invoke(implLookup, vmClass, "attach", attachType);
            Method invokeWA = attachMh.getClass().getMethod("invokeWithArguments", Object[].class);

            String pid = String.valueOf(java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0]);
            Object vm = invokeWA.invoke(attachMh, (Object) new Object[]{pid});
            if (vm == null) {
                LOG.warn("PML: Unsafe self-attach returned null VM");
                return null;
            }

            String jar = System.getProperty("pml.agent.jar", "");
            if (jar == null || jar.trim().isEmpty()) {
                jar = detectAgentJarPath();
            }
            if (jar == null || jar.trim().isEmpty()) {
                LOG.warn("PML: Unsafe self-attach cannot load agent: jar path not found");
                return instrumentation;
            }

            Object loadAgentType = methodType2.invoke(null, void.class, String.class);
            Object loadAgentMh = lookupFindVirtual.invoke(implLookup, vmClass, "loadAgent", loadAgentType);
            invokeWA.invoke(loadAgentMh, (Object) new Object[]{vm, jar});
            selfAttachTriggered = true;
            LOG.info("PML: Unsafe+IMPL_LOOKUP self-attach loadAgent(" + jar + ")");

            // detach
            try {
                Object detachType = methodType1.invoke(null, void.class);
                Object detachMh = lookupFindVirtual.invoke(implLookup, vmClass, "detach", detachType);
                invokeWA.invoke(detachMh, (Object) new Object[]{vm});
            } catch (Throwable ignored) {
            }

            return instrumentation;
        } catch (Throwable t) {
            LOG.warn("PML: Unsafe instrumentation path failed: " + rootMessage(t));
        }
        return null;
    }

    private static @NotNull String rootMessage(@NotNull Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) cur = cur.getCause();
        String msg = cur.toString();
        if (msg == null || msg.trim().isEmpty()) msg = t.toString();
        return t == cur ? msg : (t.toString() + " (cause: " + msg + ")");
    }

    /** На случай, когда адаптеру нужна Instrumentation для retransformation. */
    public static @Nullable Instrumentation instrumentation() {
        return instrumentation;
    }
}
