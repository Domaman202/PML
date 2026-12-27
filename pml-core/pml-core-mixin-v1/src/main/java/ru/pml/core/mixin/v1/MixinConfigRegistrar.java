package ru.pml.core.mixin.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.core.json.ModJsonParser;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.meta.ModMetadata;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Находит mixin-конфиги, объявленные в {@code pml.mod.json}.
 * <p>
 * Класс намеренно не знает о Mixin и не использует reflection: он только
 * собирает имена конфигов. Регистрацию выполняет платформенный мост/агент.
 * </p>
 */
public final class MixinConfigRegistrar {

    private MixinConfigRegistrar() {
    }

    /**
     * Идемпотентное перечисление конфигов (дубликаты по имени отбрасываются).
     *
     * @param loader classloader для поиска ресурсов (может быть {@code null})
     * @param log логгер (может быть {@code null})
     * @return список имён mixin-конфигов (не {@code null})
     */
    public static @NotNull List<String> discover(@Nullable ClassLoader loader, @Nullable Logger log) {
        return discover(loader, log, defaultPmlModsDir());
    }

    /**
     * Идемпотентное перечисление конфигов из classpath и указанной директории pml-mods.
     *
     * @param loader classloader для поиска ресурсов (может быть {@code null})
     * @param log логгер (может быть {@code null})
     * @param pmlModsDir директория с PML-модами (может быть {@code null})
     * @return список имён mixin-конфигов (не {@code null})
     */
    public static @NotNull List<String> discover(@Nullable ClassLoader loader, @Nullable Logger log, @Nullable File pmlModsDir) {
        ClassLoader effective = loader != null ? loader : MixinConfigRegistrar.class.getClassLoader();
        Set<String> configs = new LinkedHashSet<String>();
        // Встроенный мост (Minecraft Identifier -> PML Identifier)
        if (effective.getResource("pml-builtin.mixins.json") != null) {
            configs.add("pml-builtin.mixins.json");
        }
        discoverFromClasspath(effective, log, configs);
        discoverFromPmlModsDir(pmlModsDir, log, configs);
        return new ArrayList<String>(configs);
    }

    private static void discoverFromClasspath(@NotNull ClassLoader effective, @Nullable Logger log, @NotNull Set<String> configs) {
        try {
            Enumeration<URL> mods = effective.getResources(ModJsonParser.FILE_NAME);
            while (mods.hasMoreElements()) {
                URL url = mods.nextElement();
                ModMetadata metadata;
                try (InputStream in = url.openStream();
                     Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    metadata = new ModJsonParser().parse(reader);
                } catch (Exception e) {
                    if (log != null) {
                        log.warn("PML: cannot read " + url + ": " + e.getMessage());
                    }
                    continue;
                }
                collectConfigs(effective, metadata, log, configs);
            }
        } catch (Exception e) {
            if (log != null) {
                log.error("PML: failed to scan pml.mod.json for mixins", e);
            }
        }
    }

    private static void discoverFromPmlModsDir(@Nullable File pmlModsDir, @Nullable Logger log, @NotNull Set<String> configs) {
        if (pmlModsDir == null || !pmlModsDir.isDirectory()) {
            return;
        }
        File[] jars = pmlModsDir.listFiles((dir, name) -> name.endsWith(".jar") || name.endsWith(".zip"));
        if (jars == null) {
            return;
        }
        for (File jar : jars) {
            try (JarFile jf = new JarFile(jar)) {
                JarEntry entry = jf.getJarEntry(ModJsonParser.FILE_NAME);
                if (entry == null) continue;
                ModMetadata metadata;
                try (InputStream in = jf.getInputStream(entry);
                     Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    metadata = new ModJsonParser().parse(reader);
                }
                for (String name : metadata.mixins()) {
                    if (name == null || name.trim().isEmpty()) continue;
                    if (jf.getJarEntry(name) == null) {
                        if (log != null) {
                            log.warn("PML: mixin config " + name + " from " + metadata.id()
                                    + " is missing in " + jar.getName());
                        }
                        continue;
                    }
                    configs.add(name);
                }
            } catch (Exception e) {
                if (log != null) {
                    log.warn("PML: failed to scan mixin configs in " + jar + ": " + e.getMessage());
                }
            }
        }
    }

    private static void collectConfigs(@NotNull ClassLoader effective, @NotNull ModMetadata metadata,
                                       @Nullable Logger log, @NotNull Set<String> configs) {
        for (String name : metadata.mixins()) {
            if (name == null || name.trim().isEmpty()) {
                continue;
            }
            if (effective.getResource(name) == null) {
                if (log != null) {
                    log.warn("PML: mixin config " + name + " from " + metadata.id()
                            + " is missing on classpath");
                }
                continue;
            }
            configs.add(name);
        }
    }

    private static @Nullable File defaultPmlModsDir() {
        String value = System.getProperty("pml.pml-mods.dir", "pml-mods");
        if (value == null || value.trim().isEmpty()) return null;
        return new File(value);
    }
}
