package ru.pml.core.json;

import ru.pml.loader.api.Logger;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.Side;
import ru.pml.loader.api.UniversalMod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.loader.api.meta.ModMetadata;

import java.io.File;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Ищет `pml.mod.json` в classpath и инстанцирует подходящие entrypoints. */
public final class ModDiscoverer {

    private final ModJsonParser parser = new ModJsonParser();
    private final Side side;
    private final Logger log;

    /**
     * Создаёт discoverer.
     *
     * @param side сторона запуска (не {@code null})
     */
    public ModDiscoverer(@NotNull Side side) {
        this(side, null);
    }

    /** {@code log} опционален: через него сообщается о пропущенных модах. */
    /** {@code log} опционален: через него сообщается о пропущенных модах.
     *
     * @param side сторона запуска (не {@code null})
     * @param log логгер (может быть {@code null})
     */
    public ModDiscoverer(@NotNull Side side, @Nullable Logger log) {
        this.side = side;
        this.log = log;
    }

    /**
     * Ищет и загружает моды из classpath/каталогов.
     *
     * @param loader classloader (может быть {@code null}, тогда используется classloader discoverer'а)
     * @return список контейнеров модов (не {@code null})
     * @throws IOException при ошибке чтения ресурсов
     */
    public @NotNull List<ModContainer> discover(@Nullable ClassLoader loader) throws IOException {
        ClassLoader effective = loader != null ? loader : ModDiscoverer.class.getClassLoader();
        Enumeration<URL> resources = effective.getResources(ModJsonParser.FILE_NAME);
        List<ModContainer> result = new ArrayList<ModContainer>();
        Set<String> seenUrls = new HashSet<String>();
        Set<String> seenIds = new HashSet<String>();

        while (resources.hasMoreElements()) {
            URL url = resources.nextElement();
            String key = String.valueOf(url);
            if (!seenUrls.add(key)) continue;
            try {
                ModContainer container = read(url, effective);
                if (container != null) {
                    String id = container.metadata().id();
                    if (id != null && !seenIds.add(id)) continue;
                    result.add(container);
                }
            } catch (Exception e) {
                if (log != null) {
                    log.error("PML: skipped mod from " + url, e);
                } else {
                    ru.pml.loader.api.Logger.get("PML").warn("skipped mod from " + url + ": " + e);
                }
            }
        }
        // Резервный путь: сканировать каталог mods/ (JPMS/загрузчики модулей могут скрывать ресурсы от getResources()).
        discoverFromModsDir(result, seenUrls, seenIds, effective);
        // PML-моды грузятся из папки pml-mods на одном уровне с mods/ (Forge/NeoForge/Fabric)
        // или plugins/ (Paper/Folia). Имя по умолчанию "pml-mods", переопределяется
        // системным свойством -Dpml.pml-mods.dir=<путь>.
        discoverFromPmlModsDir(result, seenUrls, seenIds, effective);
        return result;
    }

    private void discoverFromModsDir(List<ModContainer> result, Set<String> seenUrls, Set<String> seenIds, ClassLoader loader) {
        java.io.File modsDir = new java.io.File(System.getProperty("pml.mods.dir", "mods"));
        if (!modsDir.isDirectory()) return;
        java.io.File[] jars = modsDir.listFiles(new java.io.FilenameFilter() {
            public boolean accept(java.io.File dir, String name) {
                return name.endsWith(".jar");
            }
        });
        if (jars == null) return;
        for (java.io.File jar : jars) {
            java.util.jar.JarFile jf = null;
            try {
                jf = new java.util.jar.JarFile(jar);
                java.util.jar.JarEntry entry = jf.getJarEntry(ModJsonParser.FILE_NAME);
                if (entry == null) continue;
                URL url = new URL("jar:" + jar.toURI().toURL() + "!/" + ModJsonParser.FILE_NAME);
                String key = String.valueOf(url);
                if (!seenUrls.add(key)) continue;
                // Используем URLClassLoader поверх jar, чтобы загрузить классы точек входа.
                URLClassLoader jarLoader = createModClassLoader(jar, loader);
                ModContainer container = read(url, jarLoader);
                if (container != null) {
                    String id = container.metadata().id();
                    if (id != null && !seenIds.add(id)) continue;
                    result.add(container);
                }
            } catch (Exception e) {
                if (log != null) {
                    log.error("PML: skipped mod jar " + jar, e);
                } else {
                    ru.pml.loader.api.Logger.get("PML").warn("skipped mod jar " + jar + ": " + e);
                }
            } finally {
                if (jf != null) try { jf.close(); } catch (IOException ignored) {}
            }
        }
    }

    /**
     * Сканирует каталог PML-модов {@code pml-mods/} (одноуровневый с {@code mods/} /
     * {@code plugins/}) и подбирает из каждого .jar/.zip запись {@code pml.mod.json}.
     * Каждый jar загружается через собственный {@link URLClassLoader}, чтобы
     * классы точек входа мода были доступны.
     */
    private void discoverFromPmlModsDir(List<ModContainer> result, Set<String> seenUrls, Set<String> seenIds, ClassLoader loader) {
        File pmlModsDir = new File(System.getProperty("pml.pml-mods.dir", "pml-mods"));
        if (!pmlModsDir.isDirectory()) {
            if (log != null) {
                log.debug("PML: pml-mods dir not found: " + pmlModsDir.getAbsolutePath());
            }
            return;
        }
        File[] jars = pmlModsDir.listFiles(new FilenameFilter() {
            public boolean accept(File dir, String name) {
                return name.endsWith(".jar") || name.endsWith(".zip");
            }
        });
        if (jars == null) return;
        if (log != null) {
            log.info("PML: scanning pml-mods dir " + pmlModsDir.getAbsolutePath() + " (" + jars.length + " jar(s))");
        }
        for (File jar : jars) {
            JarFile jf = null;
            try {
                jf = new JarFile(jar);
                JarEntry entry = jf.getJarEntry(ModJsonParser.FILE_NAME);
                if (entry == null) continue;
                URL url = new URL("jar:" + jar.toURI().toURL() + "!/" + ModJsonParser.FILE_NAME);
                String key = String.valueOf(url);
                if (!seenUrls.add(key)) continue;
                URLClassLoader jarLoader = createModClassLoader(jar, loader);
                ModContainer container = read(url, jarLoader);
                if (container != null) {
                    String id = container.metadata().id();
                    if (id != null && !seenIds.add(id)) continue;
                    result.add(container);
                }
            } catch (Exception e) {
                if (log != null) {
                    log.error("PML: skipped pml-mods jar " + jar, e);
                } else {
                    ru.pml.loader.api.Logger.get("PML").warn("skipped pml-mods jar " + jar + ": " + e);
                }
            } finally {
                if (jf != null) try { jf.close(); } catch (IOException ignored) {}
            }
        }
    }

    private URLClassLoader createModClassLoader(File jar, ClassLoader parent) throws Exception {
        java.util.List<URL> urls = new java.util.ArrayList<URL>();
        urls.add(jar.toURI().toURL());
        // Make mixin/runtime classes visible to mod mixins when agent jar is known.
        String agent = System.getProperty("pml.agent.jar");
        if (agent != null && !agent.trim().isEmpty()) {
            File f = new File(agent.trim());
            if (f.isFile()) urls.add(f.toURI().toURL());
        }
        // Also try agent jar on classpath (no-agent -cp launch)
        String cp = System.getProperty("java.class.path");
        if (cp != null) {
            for (String part : cp.split(File.pathSeparator)) {
                String partTrim = part.trim();
                if (partTrim.endsWith(".jar") && (partTrim.contains("pml-loader-agent") || partTrim.contains("sponge-mixin"))) {
                    File f = new File(partTrim);
                    if (f.isFile()) {
                        URL u = f.toURI().toURL();
                        if (!urls.contains(u)) urls.add(u);
                    }
                }
            }
        }
        return new URLClassLoader(urls.toArray(new URL[0]), parent);
    }

    private ModContainer read(URL url, ClassLoader loader) throws IOException {
        ModMetadata metadata;
        try (InputStream in = url.openStream();
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            metadata = parser.parse(reader);
        }
        if (!metadata.matches(side)) {
            return null;
        }

        Set<String> instantiated = new HashSet<String>();
        List<UniversalMod> entrypoints = new ArrayList<UniversalMod>();
        for (String key : entrypointKeys()) {
            List<String> classes = metadata.entrypoints().get(key);
            if (classes == null) {
                continue;
            }
            for (String className : classes) {
                if (instantiated.add(className)) {
                    entrypoints.add(instantiate(loader, className));
                }
            }
        }
        return entrypoints.isEmpty() ? null : new ModContainer(metadata, entrypoints);
    }

    private List<String> entrypointKeys() {
        List<String> keys = new ArrayList<String>();
        keys.add("main");
        if (side.isClient()) {
            keys.add("client");
        }
        if (side.isServer()) {
            keys.add("server");
        }
        return keys;
    }

    private UniversalMod instantiate(ClassLoader loader, String className) {
        return ModEntrypointLoader.load(className, loader);
    }
}
