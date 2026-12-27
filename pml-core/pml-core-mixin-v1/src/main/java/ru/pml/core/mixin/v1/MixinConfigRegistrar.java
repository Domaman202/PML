package ru.pml.core.mixin.v1;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.core.json.ModJsonParser;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.meta.ModMetadata;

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
        ClassLoader effective = loader != null ? loader : MixinConfigRegistrar.class.getClassLoader();
        Set<String> configs = new LinkedHashSet<String>();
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
        } catch (Exception e) {
            if (log != null) {
                log.error("PML: failed to scan pml.mod.json for mixins", e);
            }
        }
        return new ArrayList<String>(configs);
    }
}
