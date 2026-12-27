package ru.pml.core.json;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.NotNull;
import ru.pml.loader.api.meta.Environment;
import ru.pml.loader.api.meta.ModMetadata;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Разбор `pml.mod.json` — Gson нужен только в этом модуле. */
public final class ModJsonParser {

    public static final String FILE_NAME = "pml.mod.json";
    private static final int SCHEMA_VERSION = 1;

    /**
     * Парсит {@code pml.mod.json}.
     *
     * @param reader источник JSON (не {@code null})
     * @return метаданные мода (не {@code null})
     * @throws IllegalArgumentException если формат невалиден
     */
    public @NotNull ModMetadata parse(@NotNull Reader reader) {
        JsonElement element = new JsonParser().parse(reader);
        if (element == null || !element.isJsonObject()) {
            throw new IllegalArgumentException("pml.mod.json: root must be an object");
        }
        JsonObject root = element.getAsJsonObject();

        int schema = intOr(root, "schemaVersion", -1);
        if (schema != SCHEMA_VERSION) {
            throw new IllegalArgumentException("pml.mod.json: unsupported schemaVersion " + schema);
        }
        String id = stringOr(root, "id", null);
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("pml.mod.json: id is required (plain mod id, e.g. \"my_mod\"; allowed: [a-z0-9_.-]+, no namespace/':')");
        }
        id = id.trim();

        Map<String, List<String>> entrypoints = entrypoints(root.get("entrypoints"));
        if (entrypoints.get("main") == null || entrypoints.get("main").isEmpty()) {
            throw new IllegalArgumentException("pml.mod.json: entrypoints.main is required");
        }

        return new ModMetadata(
                schema,
                ModMetadata.canonicalizeModId(id),
                stringOr(root, "version", "0.0.0"),
                stringOr(root, "name", id),
                stringOr(root, "description", ""),
                stringList(root.get("authors")),
                stringOr(root, "license", ""),
                Environment.fromJson(stringOr(root, "environment", "*")),
                entrypoints,
                stringList(root.get("mixins")),
                modIdMap(root.get("depends"), "depends"),
                modIdMap(root.get("conflicts"), "conflicts"),
                custom(root.get("custom"))
        );
    }

    private static String stringOr(JsonObject object, String key, String fallback) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : fallback;
    }

    private static int intOr(JsonObject object, String key, int fallback) {
        JsonElement value = object.get(key);
        if (value != null && value.isJsonPrimitive()) {
            try {
                return value.getAsInt();
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static List<String> stringList(JsonElement value) {
        List<String> result = new ArrayList<String>();
        if (value == null || !value.isJsonArray()) {
            return result;
        }
        for (JsonElement item : value.getAsJsonArray()) {
            if (item.isJsonPrimitive()) {
                result.add(item.getAsString());
            }
        }
        return result;
    }

    /**
     * Карта зависимостей/конфликтов: ключи — plain mod id (option B),
     * нормализуются/валидируются через {@link ModMetadata#canonicalizeModId(String)}.
     */
    private static Map<String, String> modIdMap(JsonElement value, String field) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (value == null || !value.isJsonObject()) {
            return result;
        }
        for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
            JsonElement item = entry.getValue();
            String rawKey = entry.getKey();
            String canonicalKey;
            try {
                canonicalKey = ModMetadata.canonicalizeModId(rawKey);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("pml.mod.json: invalid mod id in " + field
                        + ": '" + rawKey + "' (expected plain mod id [a-z0-9_.-]+, no namespace/':')", e);
            }
            result.put(canonicalKey, item.isJsonPrimitive() ? item.getAsString() : item.toString());
        }
        return result;
    }

    private static Map<String, List<String>> entrypoints(JsonElement value) {
        Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
        if (value == null) {
            return result;
        }
        if (value.isJsonArray()) {
            result.put("main", stringList(value));
        } else if (value.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
                result.put(entry.getKey(), stringList(entry.getValue()));
            }
        }
        return result;
    }

    private static Map<String, String> custom(JsonElement value) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (value == null || !value.isJsonObject()) {
            return result;
        }
        for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
            JsonElement item = entry.getValue();
            result.put(entry.getKey(), item.isJsonPrimitive()
                    ? item.getAsString() : item.toString());
        }
        return result;
    }
}
