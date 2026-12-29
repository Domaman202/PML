package ru.pml.api.config.v1;

import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Diff значений конфига между двумя снапшотами.
 */
public final class ConfigDiff {
    private final Map<String, String> before;
    private final Map<String, String> after;
    private final Set<String> added;
    private final Set<String> removed;
    private final Set<String> changed;

    public ConfigDiff(@NotNull Map<String, String> before, @NotNull Map<String, String> after) {
        this.before = Collections.unmodifiableMap(new LinkedHashMap<String, String>(before));
        this.after = Collections.unmodifiableMap(new LinkedHashMap<String, String>(after));
        Set<String> added = new LinkedHashSet<String>();
        Set<String> removed = new LinkedHashSet<String>();
        Set<String> changed = new LinkedHashSet<String>();
        for (String k : this.after.keySet()) {
            if (!this.before.containsKey(k)) added.add(k);
            else if (!safeEq(this.before.get(k), this.after.get(k))) changed.add(k);
        }
        for (String k : this.before.keySet()) {
            if (!this.after.containsKey(k)) removed.add(k);
        }
        this.added = Collections.unmodifiableSet(added);
        this.removed = Collections.unmodifiableSet(removed);
        this.changed = Collections.unmodifiableSet(changed);
    }

    public @NotNull Map<String, String> before() { return before; }
    public @NotNull Map<String, String> after() { return after; }
    public @NotNull Set<String> added() { return added; }
    public @NotNull Set<String> removed() { return removed; }
    public @NotNull Set<String> changed() { return changed; }
    public boolean isEmpty() { return added.isEmpty() && removed.isEmpty() && changed.isEmpty(); }

    private static boolean safeEq(String a, String b) { return a == null ? b == null : a.equals(b); }
}
