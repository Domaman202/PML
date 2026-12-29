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
        private final Map<String, String> before;
        private final Map<String, String> added;
        private final Map<String, String> removed;
        private final Map<String, String> changed;

        public Reload(@NotNull String name, @NotNull String path, @NotNull Map<String, String> values) {
            this(name, path, values, Collections.<String, String>emptyMap());
        }

        public Reload(@NotNull String name, @NotNull String path, @NotNull Map<String, String> values, @NotNull Map<String, String> before) {
            this.name = name == null ? "" : name;
            this.path = path == null ? "" : path;
            this.values = values == null
                    ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<String, String>(values));
            this.before = before == null
                    ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<String, String>(before));
            Map<String, String> added = new LinkedHashMap<String, String>();
            Map<String, String> removed = new LinkedHashMap<String, String>();
            Map<String, String> changed = new LinkedHashMap<String, String>();
            for (Map.Entry<String, String> e : this.values.entrySet()) {
                if (!this.before.containsKey(e.getKey())) added.put(e.getKey(), e.getValue());
                else {
                    String old = this.before.get(e.getKey());
                    if (old == null ? e.getValue() != null : !old.equals(e.getValue())) changed.put(e.getKey(), e.getValue());
                }
            }
            for (Map.Entry<String, String> e : this.before.entrySet()) {
                if (!this.values.containsKey(e.getKey())) removed.put(e.getKey(), e.getValue());
            }
            this.added = Collections.unmodifiableMap(added);
            this.removed = Collections.unmodifiableMap(removed);
            this.changed = Collections.unmodifiableMap(changed);
        }

        public @NotNull String name() { return name; }

        public @NotNull String path() { return path; }

        public @NotNull Map<String, String> values() { return values; }

        /** Значения до reload. */
        public @NotNull Map<String, String> before() { return before; }
        /** Ключи/значения, добавленные reload-ом. */
        public @NotNull Map<String, String> added() { return added; }
        /** Ключи/значения, удалённые reload-ом. */
        public @NotNull Map<String, String> removed() { return removed; }
        /** Ключи с изменёнными значениями (новые значения). */
        public @NotNull Map<String, String> changed() { return changed; }
        public boolean hasDiff() { return !added.isEmpty() || !removed.isEmpty() || !changed.isEmpty(); }
    }

    /** Результат валидации конфига (после reload/apply schema). */
    public static final class Validation extends Event {
        private final String name;
        private final String path;
        private final java.util.List<String> errors;

        public Validation(@NotNull String name, @NotNull String path, @NotNull java.util.List<String> errors) {
            this.name = name == null ? "" : name;
            this.path = path == null ? "" : path;
            this.errors = errors == null ? java.util.Collections.<String>emptyList() : java.util.Collections.unmodifiableList(new java.util.ArrayList<String>(errors));
        }

        public @NotNull String name() { return name; }
        public @NotNull String path() { return path; }
        public @NotNull java.util.List<String> errors() { return errors; }
        public boolean isOk() { return errors.isEmpty(); }
    }
}
