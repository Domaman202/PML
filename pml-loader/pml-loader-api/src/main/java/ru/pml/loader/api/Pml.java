package ru.pml.loader.api;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Идентификатор и версия самого PML — нужны для проверки depends.
 *
 * <p>Версия берётся из ресурса {@code ru/pml/loader/pml-build.properties},
 * который генерируется Gradle из {@code project.version}. Фолбэк нужен только
 * для запуска без сборки (IDE, submodule-компиляция вручную).</p>
 */
public final class Pml {

    /** ID самого PML в системе зависимостей модов. */
    public static final @NotNull String ID = "pml";

    /** Версия PML (не {@code null}). */
    public static final @NotNull String VERSION = loadVersion();

    private static final String FALLBACK_VERSION = "0.1.0-SNAPSHOT";

    private Pml() {
    }

    private static @NotNull String loadVersion() {
        InputStream in = Pml.class.getResourceAsStream(
                "/ru/pml/loader/pml-build.properties");
        if (in == null) {
            return FALLBACK_VERSION;
        }
        try {
            Properties properties = new Properties();
            properties.load(in);
            String value = properties.getProperty("version");
            return value == null || value.trim().isEmpty() ? FALLBACK_VERSION : value.trim();
        } catch (IOException ignored) {
            return FALLBACK_VERSION;
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }
}
