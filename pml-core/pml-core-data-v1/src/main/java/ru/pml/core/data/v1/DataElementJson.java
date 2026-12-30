package ru.pml.core.data.v1;

import ru.pml.api.data.v1.DataElement;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON-сериализация переносимого {@link DataElement}.
 *
 * <p>Формат типизированный (обёртка {$, v}) чтобы не терять различие int/long/float/double/bytes.</p>
 */
final class DataElementJson {
    private DataElementJson() {}

    static Object toJson(DataElement el) {
        if (el == null || el.isNull()) return null;
        LinkedHashMap<String, Object> out = new LinkedHashMap<String, Object>();
        switch (el.type()) {
            case STRING:
                out.put("$", "s"); out.put("v", el.asString());
                break;
            case BOOLEAN:
                out.put("$", "b"); out.put("v", Boolean.valueOf(el.asBoolean()));
                break;
            case INT:
                out.put("$", "i"); out.put("v", Integer.valueOf(el.asInt()));
                break;
            case LONG:
                out.put("$", "l"); out.put("v", Long.toString(el.asLong()));
                break;
            case FLOAT:
                out.put("$", "f"); out.put("v", Double.valueOf((double) el.asFloat()));
                break;
            case DOUBLE:
                out.put("$", "d"); out.put("v", Double.valueOf(el.asDouble()));
                break;
            case BYTES:
                out.put("$", "x"); out.put("v", Base64.getEncoder().encodeToString(el.asBytes()));
                break;
            case LIST: {
                out.put("$", "list");
                List<Object> arr = new ArrayList<Object>();
                for (DataElement e : el.asList()) arr.add(toJson(e));
                out.put("v", arr);
                break;
            }
            case MAP: {
                out.put("$", "map");
                LinkedHashMap<String, Object> m = new LinkedHashMap<String, Object>();
                for (Map.Entry<String, DataElement> e : el.asMap().entrySet()) m.put(e.getKey(), toJson(e.getValue()));
                out.put("v", m);
                break;
            }
            case NULL:
            default:
                return null;
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    static DataElement fromJson(Object json) {
        if (json == null) return DataElement.ofNull();
        if (!(json instanceof Map)) {
            // tolerant fallback для нетипизированного JSON
            if (json instanceof String) return DataElement.ofString((String) json);
            if (json instanceof Boolean) return DataElement.ofBoolean(((Boolean) json).booleanValue());
            if (json instanceof Number) {
                Number n = (Number) json;
                if (n instanceof Byte || n instanceof Short || n instanceof Integer) {
                    return DataElement.ofInt(n.intValue());
                }
                if (n instanceof Long) {
                    long l = n.longValue();
                    if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return DataElement.ofInt((int) l);
                    return DataElement.ofLong(l);
                }
                double d = n.doubleValue();
                if (Double.isFinite(d) && d == Math.rint(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
                    return DataElement.ofInt((int) d);
                }
                if (Double.isFinite(d) && d == Math.rint(d) && d > Integer.MAX_VALUE && d < Long.MAX_VALUE) {
                    return DataElement.ofLong((long) d);
                }
                return DataElement.ofDouble(d);
            }
            if (json instanceof List) {
                List<DataElement> out = new ArrayList<DataElement>();
                for (Object o : (List<Object>) json) out.add(fromJson(o));
                return DataElement.ofList(out);
            }
            return DataElement.ofNull();
        }
        Map<String, Object> m = (Map<String, Object>) json;
        Object t = m.get("$");
        Object v = m.get("v");
        if (!(t instanceof String)) {
            // plain map fallback
            LinkedHashMap<String, DataElement> out = new LinkedHashMap<String, DataElement>();
            for (Map.Entry<String, Object> e : m.entrySet()) out.put(e.getKey(), fromJson(e.getValue()));
            return DataElement.ofMap(out);
        }
        String type = (String) t;
        if ("s".equals(type)) return DataElement.ofString(String.valueOf(v));
        if ("b".equals(type)) return DataElement.ofBoolean(v instanceof Boolean ? ((Boolean) v).booleanValue() : Boolean.parseBoolean(String.valueOf(v)));
        if ("i".equals(type)) return DataElement.ofInt(v instanceof Number ? ((Number) v).intValue() : Integer.parseInt(String.valueOf(v)));
        if ("l".equals(type)) return DataElement.ofLong(v instanceof Number ? ((Number) v).longValue() : Long.parseLong(String.valueOf(v)));
        if ("f".equals(type)) return DataElement.ofFloat(v instanceof Number ? ((Number) v).floatValue() : Float.parseFloat(String.valueOf(v)));
        if ("d".equals(type)) return DataElement.ofDouble(v instanceof Number ? ((Number) v).doubleValue() : Double.parseDouble(String.valueOf(v)));
        if ("x".equals(type)) return DataElement.ofBytes(Base64.getDecoder().decode(String.valueOf(v)));
        if ("list".equals(type)) {
            List<DataElement> out = new ArrayList<DataElement>();
            if (v instanceof List) for (Object o : (List<Object>) v) out.add(fromJson(o));
            return DataElement.ofList(out);
        }
        if ("map".equals(type)) {
            LinkedHashMap<String, DataElement> out = new LinkedHashMap<String, DataElement>();
            if (v instanceof Map) for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) out.put(e.getKey(), fromJson(e.getValue()));
            return DataElement.ofMap(out);
        }
        return DataElement.ofNull();
    }

    static String toJsonString(DataElement el) {
        return MiniJson.stringify(toJson(el));
    }

    static DataElement fromJsonString(String json) {
        if (json == null || json.trim().isEmpty()) return DataElement.ofNull();
        return fromJson(MiniJson.parse(json));
    }
}
