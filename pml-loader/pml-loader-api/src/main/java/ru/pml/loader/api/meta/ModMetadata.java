package ru.pml.loader.api.meta;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.pml.loader.api.Side;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Метаданные из `pml.mod.json`. */
public final class ModMetadata {

    private static final Pattern MOD_ID = Pattern.compile("[a-z0-9_.-]+");

    private final int schemaVersion;
    private final String id;
    private final String version;
    private final String name;
    private final String description;
    private final List<String> authors;
    private final String license;
    private final Environment environment;
    private final Map<String, List<String>> entrypoints;
    private final List<String> mixins;
    private final Map<String, String> depends;
    private final Map<String, String> conflicts;
    private final Map<String, String> custom;

    /**
     * Создаёт метаданные мода.
     *
     * @param schemaVersion версия схемы
     * @param id id мода (не {@code null})
     * @param version версия мода (может быть {@code null}, тогда {@code 0.0.0})
     * @param name имя (может быть {@code null})
     * @param description описание (может быть {@code null})
     * @param authors авторы (может быть {@code null})
     * @param license лицензия (может быть {@code null})
     * @param environment окружение (может быть {@code null}, тогда UNIVERSAL)
     * @param entrypoints entrypoints (может быть {@code null})
     * @param mixins mixin-конфиги (может быть {@code null})
     * @param depends зависимости (может быть {@code null})
     * @param conflicts конфликты (может быть {@code null})
     * @param custom custom-поля (может быть {@code null})
     */
    public ModMetadata(int schemaVersion, @NotNull String id, @Nullable String version, @Nullable String name,
                       @Nullable String description, @Nullable List<String> authors, @Nullable String license,
                       @Nullable Environment environment, @Nullable Map<String, List<String>> entrypoints,
                       @Nullable List<String> mixins, @Nullable Map<String, String> depends,
                       @Nullable Map<String, String> conflicts, @Nullable Map<String, String> custom) {
        this.schemaVersion = schemaVersion;
        this.id = canonicalizeModId(id);
        this.version = version == null ? "0.0.0" : version;
        this.name = name == null ? this.id : name;
        this.description = description == null ? "" : description;
        this.authors = authors == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(authors));
        this.license = license == null ? "" : license;
        this.environment = environment == null ? Environment.UNIVERSAL : environment;

        Map<String, List<String>> copiedEntrypoints = new LinkedHashMap<String, List<String>>();
        if (entrypoints != null) {
            for (Map.Entry<String, List<String>> entry : entrypoints.entrySet()) {
                copiedEntrypoints.put(entry.getKey(), entry.getValue() == null
                        ? Collections.<String>emptyList()
                        : Collections.unmodifiableList(new ArrayList<String>(entry.getValue())));
            }
        }
        this.entrypoints = Collections.unmodifiableMap(copiedEntrypoints);
        this.mixins = mixins == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(mixins));
        this.depends = depends == null
                ? Collections.<String, String>emptyMap()
                : Collections.unmodifiableMap(normalizeModIdMap(depends));
        this.conflicts = conflicts == null
                ? Collections.<String, String>emptyMap()
                : Collections.unmodifiableMap(normalizeModIdMap(conflicts));
        this.custom = custom == null
                ? Collections.<String, String>emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<String, String>(custom));
    }

    /** @return версия схемы */
    public int schemaVersion() {
        return schemaVersion;
    }

    /**
     * Канонизирует и валидирует mod id по контракту PML (option B).
     * <p>Mod id — это plain string без namespace и без {@code ':'}:
     * непустой, соответствует {@code [a-z0-9_.-]+} (строчные буквы, цифры,
     * подчёркивание, точка, дефис). Пример: {@code "demo"}, {@code "my_mod.core"}.
     * Формы с namespace ({@code "mymod:core"}) не допускаются.</p>
     *
     * @throws IllegalArgumentException если id null/пустой/невалидный
     */
    /** Канонизирует и валидирует mod id. @param raw исходный id @return канонический id @throws IllegalArgumentException если id невалиден */
    public static @NotNull String canonicalizeModId(@Nullable String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Mod id is required");
        }
        String id = raw.trim();
        if (id.isEmpty()) {
            throw new IllegalArgumentException("Mod id is required");
        }
        if (id.indexOf(':') >= 0) {
            throw new IllegalArgumentException("Mod id must not contain ':' (namespace is not allowed): '" + raw + "'");
        }
        if (!MOD_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid mod id '" + raw + "': expected [a-z0-9_.-]+");
        }
        return id;
    }

    /** @return id мода (не {@code null}) */
    public @NotNull String id() {
        return id;
    }

    /** @return версия мода (не {@code null}) */
    public @NotNull String version() {
        return version;
    }

    /** @return имя мода (не {@code null}) */
    public @NotNull String name() {
        return name;
    }

    /** @return описание (не {@code null}) */
    public @NotNull String description() {
        return description;
    }

    /** @return авторы (не {@code null}, immutable) */
    public @NotNull List<String> authors() {
        return authors;
    }

    /** @return лицензия (не {@code null}) */
    public @NotNull String license() {
        return license;
    }

    /** @return окружение (не {@code null}) */
    public @NotNull Environment environment() {
        return environment;
    }

    /** @return entrypoints (не {@code null}, immutable) */
    public @NotNull Map<String, List<String>> entrypoints() {
        return entrypoints;
    }

    /** Имена mixin-конфигов из раздела {@code mixins} файла {@code pml.mod.json}. */
    /** @return имена mixin-конфигов (не {@code null}, immutable) */
    public @NotNull List<String> mixins() {
        return mixins;
    }

    /** @return зависимости (не {@code null}, immutable) */
    public @NotNull Map<String, String> depends() {
        return depends;
    }

    /** @return конфликты (не {@code null}, immutable) */
    public @NotNull Map<String, String> conflicts() {
        return conflicts;
    }

    /** @return custom-поля (не {@code null}, immutable) */
    public @NotNull Map<String, String> custom() {
        return custom;
    }

    /** Проверяет совместимость с указанной стороной. @param side сторона @return {@code true} если подходит */
    public boolean matches(@NotNull Side side) {
        return environment == Environment.UNIVERSAL
                || (side.isClient() && environment == Environment.CLIENT)
                || (side.isServer() && environment == Environment.SERVER);
    }

    /**
     * Нормализует и валидирует ключи depends/conflicts как plain mod id.
     * Контракт: mod id — plain string ([a-z0-9_.-]+), без namespace.
     */
    private static Map<String, String> normalizeModIdMap(Map<String, String> source) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : source.entrySet()) {
            String key = entry.getKey();
            String canonical = canonicalizeModId(key);
            result.put(canonical, entry.getValue());
        }
        return result;
    }
}
