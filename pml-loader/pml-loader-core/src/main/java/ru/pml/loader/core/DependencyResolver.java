package ru.pml.loader.core;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.loader.api.Logger;
import ru.pml.loader.api.ModContainer;
import ru.pml.loader.api.version.Version;
import ru.pml.loader.api.version.VersionRange;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ru.pml.loader.api.meta.ModMetadata;

/** Проверяет depends/conflicts и сортирует моды по зависимостям. */
public final class DependencyResolver {

    public static final class Resolution {
        private final List<ModContainer> ordered;
        private final List<String> errors;

        private Resolution(List<ModContainer> ordered, List<String> errors) {
            this.ordered = Collections.unmodifiableList(new ArrayList<ModContainer>(ordered));
            this.errors = Collections.unmodifiableList(new ArrayList<String>(errors));
        }

        /** @return упорядоченный список модов */
        public @NotNull List<ModContainer> ordered() {
            return ordered;
        }

        /** @return ошибки разрешения */
        public @NotNull List<String> errors() {
            return errors;
        }

        /** @return {@code true}, если ошибок нет */
        public boolean ok() {
            return errors.isEmpty();
        }
    }

    /** Разрешает зависимости. @param mods найденные моды @param provided внешние версии @param log логгер @return результат */
    public @NotNull Resolution resolve(@Nullable Collection<ModContainer> mods,
                              @Nullable Map<String, String> provided,
                              @NotNull Logger log) {
        Map<String, ModContainer> byId = new LinkedHashMap<String, ModContainer>();
        Map<String, Version> available = new LinkedHashMap<String, Version>();
        List<String> errors = new ArrayList<String>();
        Set<String> invalid = new HashSet<String>();

        for (Map.Entry<String, String> entry : provided.entrySet()) {
            String providedId = canonicalModId(entry.getKey());
            try {
                available.put(providedId, Version.parse(entry.getValue()));
            } catch (IllegalArgumentException e) {
                errors.add("invalid provided version for " + providedId + ": " + e.getMessage());
            }
        }

        for (ModContainer container : mods) {
            String id = modId(container);
            if (byId.containsKey(id)) {
                errors.add("duplicate mod id: " + id);
                invalid.add(id);
                continue;
            }
            byId.put(id, container);
            try {
                available.put(id, Version.parse(container.metadata().version()));
            } catch (IllegalArgumentException e) {
                errors.add("invalid version for " + id + ": " + e.getMessage());
                invalid.add(id);
            }
        }

        for (ModContainer container : mods) {
            String id = modId(container);
            for (Map.Entry<String, String> dep : container.metadata().depends().entrySet()) {
                String depId = canonicalModId(dep.getKey());
                Version found = available.get(depId);
                if (found == null) {
                    errors.add(id + " requires missing mod " + depId);
                    invalid.add(id);
                    continue;
                }
                VersionRange range;
                try {
                    range = VersionRange.parse(dep.getValue());
                } catch (IllegalArgumentException e) {
                    errors.add(id + " has invalid constraint for " + depId + ": " + e.getMessage());
                    invalid.add(id);
                    continue;
                }
                if (!range.matches(found)) {
                    errors.add(id + " requires " + depId + " " + range + ", found " + found);
                    invalid.add(id);
                }
            }
            for (Map.Entry<String, String> conflict : container.metadata().conflicts().entrySet()) {
                String conflictId = canonicalModId(conflict.getKey());
                Version found = available.get(conflictId);
                if (found == null) {
                    continue;
                }
                VersionRange range;
                try {
                    range = VersionRange.parse(conflict.getValue());
                } catch (IllegalArgumentException e) {
                    errors.add(id + " has invalid conflict constraint for " + conflictId
                            + ": " + e.getMessage());
                    invalid.add(id);
                    continue;
                }
                if (range.matches(found)) {
                    errors.add(id + " conflicts with " + conflictId + " " + found);
                    invalid.add(id);
                }
            }
        }

        propagateInvalid(byId, invalid, errors);

        List<ModContainer> ordered = sort(byId, errors, invalid);
        for (String error : errors) {
            log.error("PML: dependency error: " + error, null);
        }
        return new Resolution(ordered, errors);
    }

    /** Моды, зависящие от невалидного мода, тоже становятся невалидными. */
    private void propagateInvalid(Map<String, ModContainer> byId, Set<String> invalid,
                                  List<String> errors) {
        boolean changed;
        do {
            changed = false;
            for (ModContainer container : byId.values()) {
                String id = modId(container);
                if (invalid.contains(id)) {
                    continue;
                }
                for (String dep : container.metadata().depends().keySet()) {
                    String depId = canonicalModId(dep);
                    if (invalid.contains(depId)) {
                        invalid.add(id);
                        errors.add(id + " disabled because dependency " + depId + " is invalid");
                        changed = true;
                        break;
                    }
                }
            }
        } while (changed);
    }

    private List<ModContainer> sort(Map<String, ModContainer> byId, List<String> errors,
                                    Set<String> invalid) {
        List<ModContainer> ordered = new ArrayList<ModContainer>();
        Set<String> done = new HashSet<String>();
        Set<String> visiting = new HashSet<String>();
        for (String id : byId.keySet()) {
            visit(id, byId, ordered, done, visiting, errors, invalid);
        }
        return ordered;
    }

    private void visit(String id, Map<String, ModContainer> byId, List<ModContainer> ordered,
                       Set<String> done, Set<String> visiting, List<String> errors,
                       Set<String> invalid) {
        if (done.contains(id) || invalid.contains(id) || !byId.containsKey(id)) {
            return;
        }
        if (!visiting.add(id)) {
            errors.add("dependency cycle involving " + id);
            invalid.addAll(visiting);
            return;
        }
        for (String dep : byId.get(id).metadata().depends().keySet()) {
            String depId = canonicalModId(dep);
            if (byId.containsKey(depId)) {
                visit(depId, byId, ordered, done, visiting, errors, invalid);
            }
        }
        visiting.remove(id);
        if (done.add(id) && !invalid.contains(id)) {
            ordered.add(byId.get(id));
        }
    }

    private static String modId(ModContainer container) {
        return container.metadata().id();
    }

    /**
     * Канонизирует ID мода как plain mod id (option B).
     * Невалидный ключ оставляется как есть, чтобы резолвер сообщил о
     * missing/invalid зависимости, а не упал неожиданным исключением.
     */
    private static String canonicalModId(String id) {
        if (id == null) {
            return null;
        }
        try {
            return ModMetadata.canonicalizeModId(id);
        } catch (IllegalArgumentException e) {
            return id;
        }
    }
}
