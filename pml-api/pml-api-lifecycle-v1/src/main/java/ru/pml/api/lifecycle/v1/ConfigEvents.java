package ru.pml.api.lifecycle.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** События конфигурации. */
@Stable
public final class ConfigEvents {
    private ConfigEvents() {}

    /** Конфиг был перезагружен. */
    public static final class Reload extends Event {
        private final String name;
        private final String path;
        private final Map<String, String> values;

        public Reload(@NotNull String name, @NotNull String path, @NotNull Map<String, String> values) {
            this.name = name == null ? "" : name;
            this.path = path == null ? "" : path;
            this.values = values == null
                    ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<String, String>(values));
        }

        public @NotNull String name() { return name; }

        public @NotNull String path() { return path; }

        public @NotNull Map<String, String> values() { return values; }
    }
}
