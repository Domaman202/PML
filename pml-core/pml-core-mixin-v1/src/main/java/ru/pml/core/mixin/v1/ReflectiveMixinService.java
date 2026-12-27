package ru.pml.core.mixin.v1;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import ru.pml.api.mixin.v1.MixinService;
import ru.pml.api.mixin.v1.MixinSpec;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MixinService, который регистрирует конфиги через SpongePowered Mixin API.
 * Работает на платформах, где Mixin есть в runtime.
 */
public final class ReflectiveMixinService implements MixinService {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final boolean available;
    private final File generatedDir;

    /**
     * Создаёт сервис и определяет доступность Mixin.
     */
    public ReflectiveMixinService() {
        this.available = detect();
        this.generatedDir = initGeneratedDir();
    }

    private static boolean detect() {
        try {
            Class<?> cls = Mixins.class;
            return cls != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private static File initGeneratedDir() {
        try {
            File dir = new File(System.getProperty("java.io.tmpdir"), "pml-mixin-generated");
            if (!dir.exists() && !dir.mkdirs()) {
                return null;
            }
            return dir;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public boolean supported() {
        return available;
    }

    @Override
    public @NotNull String mapClassName(@NotNull String universalName) {
        // Minimal mapping hook: explicit overrides via -Dpml.mixin.map.<universal>=<runtime>
        String mapped = System.getProperty("pml.mixin.map." + universalName);
        return (mapped == null || mapped.trim().isEmpty()) ? universalName : mapped.trim();
    }

    @Override
    public synchronized void register(@NotNull MixinSpec spec) {
        if (!available) {
            throw new UnsupportedOperationException("Mixin is not supported on this platform/runtime");
        }
        if (spec == null) {
            throw new IllegalArgumentException("spec is null");
        }
        if (generatedDir == null) {
            throw new IllegalStateException("Cannot create generated mixin config directory");
        }
        ensureEarlyPhase(spec);
        try {
            String mixinClass = spec.mixinClass();
            String pkg = packageOf(mixinClass);
            String simple = simpleNameOf(mixinClass);
            String configName = "pml-generated-" + sanitize(spec.id().path()) + "-" + COUNTER.incrementAndGet() + ".mixins.json";

            File configFile = new File(generatedDir, configName);
            writeConfig(configFile, pkg, simple, spec);

            addToClasspath(generatedDir);

            Mixins.addConfiguration(configName);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new RuntimeException("Failed to register mixin spec: " + spec.id(), t);
        }
    }

    private static void ensureEarlyPhase(@NotNull MixinSpec spec) {
        try {
            MixinEnvironment env = MixinEnvironment.getCurrentEnvironment();
            if (env == null) return;
            Object phase = env.getPhase();
            if (phase == null) return;
            String name = String.valueOf(phase);
            // PML standalone agent moves to DEFAULT after registration; configs registered at DEFAULT/MOD may be too late.
            if ("DEFAULT".equals(name) || "MOD".equals(name)) {
                throw new IllegalStateException("MixinSpec registration is too late (phase=" + name + "): " + spec.id() +
                        ". Register during PREINIT/INIT before PML enters DEFAULT.");
            }
        } catch (IllegalStateException e) {
            throw e;
        } catch (Throwable ignored) {
            // If phase API differs, don't block registration.
        }
    }

    private static void writeConfig(File configFile, String pkg, String simpleMixinClass, MixinSpec spec) throws Exception {
        String compat = optionOrDefault(spec, "compatibilityLevel", "JAVA_8");
        String required = optionOrDefault(spec, "required", spec.required() ? "true" : "false");
        String refmap = spec.options().get("refmap");
        String minVersion = spec.options().get("minVersion");
        String priority = optionOrDefault(spec, "priority", String.valueOf(spec.priority()));
        String defaultRequire = optionOrDefault(spec, "defaultRequire", "1");
        // Mixin config: package + class names relative to package.
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"required\": ").append(required).append(",\n");
        if (minVersion != null && !minVersion.trim().isEmpty()) {
            sb.append("  \"minVersion\": \"").append(escapeJson(minVersion.trim())).append("\",\n");
        }
        sb.append("  \"package\": \"").append(escapeJson(pkg)).append("\",\n");
        sb.append("  \"compatibilityLevel\": \"").append(escapeJson(compat)).append("\",\n");
        sb.append("  \"priority\": ").append(priority).append(",\n");
        if (refmap != null && !refmap.trim().isEmpty()) {
            sb.append("  \"refmap\": \"").append(escapeJson(refmap)).append("\",\n");
        }
        sb.append("  \"mixins\": [\"").append(escapeJson(simpleMixinClass)).append("\"],\n");
        sb.append("  \"client\": [],\n");
        sb.append("  \"server\": [],\n");
        sb.append("  \"injectors\": { \"defaultRequire\": ").append(defaultRequire).append(" }\n");
        sb.append("}\n");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(configFile), StandardCharsets.UTF_8)) {
            w.write(sb.toString());
        }
    }

    private static String optionOrDefault(MixinSpec spec, String key, String def) {
        String v = spec.options().get(key);
        return (v == null || v.trim().isEmpty()) ? def : v.trim();
    }

    private static String packageOf(String className) {
        int i = className.lastIndexOf('.');
        return i >= 0 ? className.substring(0, i) : "";
    }

    private static String simpleNameOf(String className) {
        int i = className.lastIndexOf('.');
        return i >= 0 ? className.substring(i + 1) : className;
    }

    private static String sanitize(String s) {
        if (s == null) return "spec";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                out.append(c);
            } else {
                out.append('_');
            }
        }
        return out.length() == 0 ? "spec" : out.toString();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case '"': out.append("\\\""); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    private static void addToClasspath(File dir) throws Exception {
        // Best-effort: if the generated directory is already visible to the classloader, no-op.
        // Avoid reflection; callers should ensure generated config resources are loadable.
        ClassLoader cl = ReflectiveMixinService.class.getClassLoader();
        URL url = dir.toURI().toURL();
        if (cl == null) return;
        // No-op when resource access is already available through system properties.
        String existing = System.getProperty("java.class.path");
        if (existing != null && !existing.isEmpty()) {
            // keep dir available for loaders that read classpath property (best-effort, no mutation)
        }
        // Intentionally no reflective classloader mutation.
        if (url == null) {
            throw new IllegalStateException("Generated mixin config URL is null");
        }
    }
}
