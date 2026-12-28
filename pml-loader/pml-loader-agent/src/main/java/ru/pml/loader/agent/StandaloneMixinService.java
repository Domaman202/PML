package ru.pml.loader.agent;

import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.launch.platform.container.IContainerHandle;
import org.spongepowered.asm.logging.ILogger;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IMixinAuditTrail;
import org.spongepowered.asm.service.IMixinInternal;
import org.spongepowered.asm.service.IMixinService;
import org.spongepowered.asm.service.ITransformer;
import org.spongepowered.asm.service.ITransformerProvider;
import org.spongepowered.asm.util.ReEntranceLock;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collection;
import java.util.Collections;

/**
 * Minimal standalone Mixin service for plain JVM environments (e.g. Paper/Folia)
 * where LaunchWrapper/ModLauncher services are absent.
 */
public final class StandaloneMixinService implements IMixinService {

    private final ReEntranceLock lock = new ReEntranceLock(1);
    private final IClassProvider classProvider = new ClassProvider();
    private final IClassBytecodeProvider bytecodeProvider = new BytecodeProvider();
    private final ITransformerProvider transformerProvider = new TransformerProvider();
    private final IClassTracker classTracker = new ClassTracker();
    private final IMixinAuditTrail auditTrail = new AuditTrail();

    @Override
    public String getName() {
        return "PML-Standalone";
    }

    @Override
    public boolean isValid() {
        // Valid as fallback when no platform-specific service is available.
        return !hasClass("cpw.mods.modlauncher.Launcher") && !hasClass("net.minecraft.launchwrapper.Launch");
    }

    private static boolean hasClass(String name) {
        try {
            ClassLoader cl = StandaloneMixinService.class.getClassLoader();
            if (cl == null) return false;
            cl.loadClass(name);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void prepare() {
        // no-op
    }

    @Override
    public MixinEnvironment.Phase getInitialPhase() {
        return MixinEnvironment.Phase.PREINIT;
    }

    @Override
    public void offer(IMixinInternal internal) {
        // no-op
    }

    @Override
    public void init() {
        // no-op
    }

    @Override
    public void beginPhase() {
        // no-op
    }

    @Override
    public void checkEnv(Object bootSource) {
        // no-op
    }

    @Override
    public ReEntranceLock getReEntranceLock() {
        return lock;
    }

    @Override
    public IClassProvider getClassProvider() {
        return classProvider;
    }

    @Override
    public IClassBytecodeProvider getBytecodeProvider() {
        return bytecodeProvider;
    }

    @Override
    public ITransformerProvider getTransformerProvider() {
        return transformerProvider;
    }

    @Override
    public IClassTracker getClassTracker() {
        return classTracker;
    }

    @Override
    public IMixinAuditTrail getAuditTrail() {
        return auditTrail;
    }

    @Override
    public Collection<String> getPlatformAgents() {
        return Collections.singletonList("org.spongepowered.asm.launch.platform.MixinPlatformAgentDefault");
    }

    @Override
    public IContainerHandle getPrimaryContainer() {
        return new ContainerHandleVirtual(getName());
    }

    @Override
    public Collection<IContainerHandle> getMixinContainers() {
        return Collections.emptyList();
    }

    @Override
    public InputStream getResourceAsStream(String name) {
        return openResource(name);
    }

    @Override
    public String getSideName() {
        return "SERVER";
    }

    @Override
    public MixinEnvironment.CompatibilityLevel getMinCompatibilityLevel() {
        return MixinEnvironment.CompatibilityLevel.JAVA_8;
    }

    @Override
    public MixinEnvironment.CompatibilityLevel getMaxCompatibilityLevel() {
        return MixinEnvironment.CompatibilityLevel.JAVA_18;
    }

    @Override
    public ILogger getLogger(String name) {
        return new SimpleLogger(name);
    }

    private static ClassLoader cl() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        return cl != null ? cl : StandaloneMixinService.class.getClassLoader();
    }

    private static InputStream openResource(String name) {
        InputStream in = cl().getResourceAsStream(name);
        if (in != null) return in;
        ClassLoader own = StandaloneMixinService.class.getClassLoader();
        if (own != null) {
            in = own.getResourceAsStream(name);
            if (in != null) return in;
        }
        return ClassLoader.getSystemResourceAsStream(name);
    }

    private static Class<?> loadClassAny(String name, boolean initialize) throws ClassNotFoundException {
        // initialize flag is not supported without reflection; class initialization happens on first use.
        try {
            return cl().loadClass(name);
        } catch (ClassNotFoundException ignored) {
        }
        try {
            ClassLoader own = StandaloneMixinService.class.getClassLoader();
            if (own != null) return own.loadClass(name);
        } catch (ClassNotFoundException ignored) {
        }
        ClassLoader sys = ClassLoader.getSystemClassLoader();
        if (sys != null) return sys.loadClass(name);
        throw new ClassNotFoundException(name);
    }

    static final class ClassProvider implements IClassProvider {
        @Override
        public URL[] getClassPath() {
            return new URL[0];
        }

        @Override
        public Class<?> findClass(String name) throws ClassNotFoundException {
            return loadClassAny(name, true);
        }

        @Override
        public Class<?> findClass(String name, boolean initialize) throws ClassNotFoundException {
            return loadClassAny(name, initialize);
        }

        @Override
        public Class<?> findAgentClass(String name, boolean initialize) throws ClassNotFoundException {
            ClassLoader own = StandaloneMixinService.class.getClassLoader();
            if (own != null) return own.loadClass(name);
            return loadClassAny(name, initialize);
        }
    }

    static final class BytecodeProvider implements IClassBytecodeProvider {
        @Override
        public org.objectweb.asm.tree.ClassNode getClassNode(String name) throws ClassNotFoundException, IOException {
            return getClassNode(name, true);
        }

        @Override
        public org.objectweb.asm.tree.ClassNode getClassNode(String name, boolean runTransformers) throws ClassNotFoundException, IOException {
            return getClassNode(name, runTransformers, 0);
        }

        @Override
        public org.objectweb.asm.tree.ClassNode getClassNode(String name, boolean runTransformers, int readerFlags) throws ClassNotFoundException, IOException {
            String path = name.replace('.', '/') + ".class";
            try (InputStream in = openResource(path)) {
                if (in == null) throw new ClassNotFoundException(name);
                byte[] bytes = readAll(in);
                org.objectweb.asm.ClassReader reader = new org.objectweb.asm.ClassReader(bytes);
                org.objectweb.asm.tree.ClassNode node = new org.objectweb.asm.tree.ClassNode();
                reader.accept(node, readerFlags);
                return node;
            }
        }
    }

    static final class TransformerProvider implements ITransformerProvider {
        @Override
        public Collection<ITransformer> getTransformers() {
            return Collections.emptyList();
        }

        @Override
        public Collection<ITransformer> getDelegatedTransformers() {
            return Collections.emptyList();
        }

        @Override
        public void addTransformerExclusion(String name) {
            // no-op
        }
    }

    static final class ClassTracker implements IClassTracker {
        @Override
        public void registerInvalidClass(String className) {
        }

        @Override
        public boolean isClassLoaded(String className) {
            return false;
        }

        @Override
        public String getClassRestrictions(String className) {
            return "";
        }
    }

    static final class AuditTrail implements IMixinAuditTrail {
        @Override
        public void onApply(String className, String mixinName) {
        }

        @Override
        public void onPostProcess(String className) {
        }

        @Override
        public void onGenerate(String className, String generatorName) {
        }
    }

    static final class SimpleLogger implements ILogger {
        private final String name;

        SimpleLogger(String name) {
            this.name = name;
        }

        @Override
        public String getId() {
            return name;
        }

        @Override
        public String getType() {
            return "PML";
        }

        @Override
        public void catching(Throwable t) {
            ru.pml.loader.api.Logger.get("PML").error("Exception", t);
        }

        @Override
        public void catching(org.spongepowered.asm.logging.Level level, Throwable t) {
            ru.pml.loader.api.Logger.get("PML").error("Exception", t);
        }

        @Override
        public void debug(String message, Object... params) {
            // quiet
        }

        @Override
        public void debug(String message, Throwable t) {
        }

        @Override
        public void error(String message, Object... params) {
            ru.pml.loader.api.Logger.get("PML").warn("[mixin/" + name + "] ERROR " + format(message, params));
        }

        @Override
        public void error(String message, Throwable t) {
            ru.pml.loader.api.Logger.get("PML").warn("[mixin/" + name + "] ERROR " + message);
            if (t != null) ru.pml.loader.api.Logger.get("PML").error("Exception", t);
        }

        @Override
        public void fatal(String message, Object... params) {
            ru.pml.loader.api.Logger.get("PML").warn("[mixin/" + name + "] FATAL " + format(message, params));
        }

        @Override
        public void fatal(String message, Throwable t) {
            ru.pml.loader.api.Logger.get("PML").warn("[mixin/" + name + "] FATAL " + message);
            if (t != null) ru.pml.loader.api.Logger.get("PML").error("Exception", t);
        }

        @Override
        public void info(String message, Object... params) {
            ru.pml.loader.api.Logger.get("PML").info("[mixin/" + name + "] " + format(message, params));
        }

        @Override
        public void info(String message, Throwable t) {
            ru.pml.loader.api.Logger.get("PML").info("[mixin/" + name + "] " + message);
            if (t != null) ru.pml.loader.api.Logger.get("PML").error("Exception", t);
        }

        @Override
        public void log(org.spongepowered.asm.logging.Level level, String message, Object... params) {
            ru.pml.loader.api.Logger.get("PML").info("[mixin/" + name + "] " + format(message, params));
        }

        @Override
        public void log(org.spongepowered.asm.logging.Level level, String message, Throwable t) {
            ru.pml.loader.api.Logger.get("PML").info("[mixin/" + name + "] " + message);
            if (t != null) ru.pml.loader.api.Logger.get("PML").error("Exception", t);
        }

        @Override
        public <T extends Throwable> T throwing(T t) {
            return t;
        }

        @Override
        public void trace(String message, Object... params) {
        }

        @Override
        public void trace(String message, Throwable t) {
        }

        @Override
        public void warn(String message, Object... params) {
            ru.pml.loader.api.Logger.get("PML").warn("[mixin/" + name + "] WARN " + format(message, params));
        }

        @Override
        public void warn(String message, Throwable t) {
            ru.pml.loader.api.Logger.get("PML").warn("[mixin/" + name + "] WARN " + message);
            if (t != null) ru.pml.loader.api.Logger.get("PML").error("Exception", t);
        }

        private static String format(String message, Object... params) {
            if (message == null) return "null";
            if (params == null || params.length == 0) return message;
            StringBuilder sb = new StringBuilder();
            int pi = 0;
            for (int i = 0; i < message.length(); i++) {
                if (i + 1 < message.length() && message.charAt(i) == '{' && message.charAt(i + 1) == '}'
                        && pi < params.length) {
                    sb.append(String.valueOf(params[pi++]));
                    i++;
                } else {
                    sb.append(message.charAt(i));
                }
            }
            return sb.toString();
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) >= 0) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
}
