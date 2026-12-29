package ru.pml.core.config.v1;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.io.StringReader;
import java.util.Properties;

/** Простейшие форматы конфигов: properties/json/yaml/toml (flat + dotted sections). */
final class ConfigFormats {
    private ConfigFormats() {}

    static String detectFormat(Path file) {
        String n = file.getFileName().toString().toLowerCase();
        if (n.endsWith(".json")) return "json";
        if (n.endsWith(".yml") || n.endsWith(".yaml")) return "yaml";
        if (n.endsWith(".toml")) return "toml";
        return "properties";
    }

    static Map<String, String> read(Path file) throws IOException {
        String fmt = detectFormat(file);
        String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if ("json".equals(fmt)) return flattenJson(text);
        if ("yaml".equals(fmt)) return parseYaml(text);
        if ("toml".equals(fmt)) return parseToml(text);
        // properties
        Properties p = new Properties();
        try (StringReader r = new StringReader(text)) { p.load(r); }
        Map<String,String> out = new LinkedHashMap<String,String>();
        for (String k : p.stringPropertyNames()) out.put(k, p.getProperty(k));
        return out;
    }

    static void write(Path file, Map<String, String> values) throws IOException {
        String fmt = detectFormat(file);
        String text;
        if ("json".equals(fmt)) text = toJson(values);
        else if ("yaml".equals(fmt)) text = toYaml(values);
        else if ("toml".equals(fmt)) text = toToml(values);
        else text = toProperties(values);
        Files.createDirectories(file.getParent());
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String toProperties(Map<String,String> values) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String,String> e : values.entrySet()) sb.append(escapeProp(e.getKey())).append("=").append(escapeProp(e.getValue())).append('\n');
        return sb.toString();
    }
    private static String escapeProp(String s) { return s == null ? "" : s.replace("\\","\\\\").replace("\n","\\n").replace("\r","\\r"); }

    private static String toJson(Map<String,String> values) {
        Map<String,Object> tree = unflatten(values);
        return jsonObj(tree, 0) + "\n";
    }
    @SuppressWarnings("unchecked")
    private static String jsonObj(Map<String,Object> map, int indent) {
        String pad = pad(indent); String pad2 = pad(indent+1);
        StringBuilder sb = new StringBuilder("{\n");
        int i=0;
        for (Map.Entry<String,Object> e : map.entrySet()) {
            if (i++>0) sb.append(",\n");
            sb.append(pad2).append('"').append(jsonEsc(e.getKey())).append('"').append(": ");
            sb.append(jsonVal(e.getValue(), indent+1));
        }
        if (!map.isEmpty()) sb.append('\n');
        sb.append(pad).append('}');
        return sb.toString();
    }
    @SuppressWarnings("unchecked")
    private static String jsonVal(Object v, int indent) {
        if (v instanceof Map) return jsonObj((Map<String,Object>) v, indent);
        if (v instanceof List) {
            List<?> l = (List<?>) v; StringBuilder sb=new StringBuilder("["); for(int i=0;i<l.size();i++){ if(i>0) sb.append(", "); sb.append(jsonScalar(String.valueOf(l.get(i)))); } sb.append("]"); return sb.toString();
        }
        return jsonScalar(String.valueOf(v));
    }
    private static String jsonScalar(String v) {
        if (v == null) return "null";
        String t=v.trim();
        if ("true".equalsIgnoreCase(t)||"false".equalsIgnoreCase(t)) return t.toLowerCase();
        try { if (t.matches("-?\\d+")) return t; } catch (Exception ignored) {}
        try { if (t.matches("-?\\d+\\.\\d+")) return t; } catch (Exception ignored) {}
        return '"' + jsonEsc(v) + '"';
    }
    private static String jsonEsc(String s){ return s==null?"":s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r"); }

    private static Map<String,String> flattenJson(String text) {
        Map<String,String> out = new LinkedHashMap<String,String>();
        // very small JSON parser for object/string/number/bool/null and arrays of scalars
        new JsonParser(text).parseObjectInto(out, "");
        return out;
    }

    static final class JsonParser {
        private final String s; private int i;
        JsonParser(String s){ this.s=s==null?"":s; }
        void parseObjectInto(Map<String,String> out, String prefix){
            skipWs(); expect('{'); skipWs();
            if (peek()=='}'){ i++; return; }
            while (true) {
                skipWs(); String key = parseString(); skipWs(); expect(':'); skipWs();
                String path = prefix.isEmpty()?key:(prefix+"."+key);
                parseValueInto(out, path);
                skipWs();
                char c = peek();
                if (c==','){ i++; continue; }
                if (c=='}'){ i++; break; }
                break;
            }
        }
        void parseValueInto(Map<String,String> out, String path){
            skipWs(); char c=peek();
            if (c=='{') { parseObjectInto(out, path); }
            else if (c=='[') { out.put(path, parseArrayAsString()); }
            else if (c=='"') out.put(path, parseString());
            else out.put(path, parseBare());
        }
        String parseArrayAsString(){
            expect('['); skipWs(); List<String> items=new ArrayList<String>();
            if (peek()==']'){ i++; return ""; }
            while(true){ skipWs(); char c=peek(); String v = c=='"'?parseString():c=='{'?"{...}":parseBare(); items.add(v); skipWs(); char n=peek(); if(n==','){i++; continue;} if(n==']'){i++; break;} break; }
            StringBuilder sb=new StringBuilder(); for(int k=0;k<items.size();k++){ if(k>0) sb.append(","); sb.append(items.get(k)); } return sb.toString();
        }
        String parseString(){ expect('"'); StringBuilder sb=new StringBuilder(); while(i<s.length()){ char c=s.charAt(i++); if(c=='"') break; if(c=='\\' && i<s.length()){ char n=s.charAt(i++); if(n=='n') sb.append('\n'); else if(n=='r') sb.append('\r'); else if(n=='t') sb.append('\t'); else sb.append(n); } else sb.append(c);} return sb.toString(); }
        String parseBare(){ int st=i; while(i<s.length()){ char c=s.charAt(i); if(c==','||c=='}'||c==']'||Character.isWhitespace(c)) break; i++; } return s.substring(st,i); }
        void skipWs(){ while(i<s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        char peek(){ return i<s.length()?s.charAt(i):0; }
        void expect(char c){ skipWs(); if(i<s.length() && s.charAt(i)==c) i++; }
    }

    private static Map<String,String> parseYaml(String text) {
        Map<String,String> out = new LinkedHashMap<String,String>();
        String[] lines = text.split("\\r?\\n");
        List<String> stack = new ArrayList<String>();
        List<Integer> indents = new ArrayList<Integer>();
        for (String raw : lines) {
            if (raw == null) continue;
            String line = raw.replace("\t","  ");
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            int indent = 0; while (indent < line.length() && line.charAt(indent)==' ') indent++;
            while (!indents.isEmpty() && indent <= indents.get(indents.size()-1).intValue()) { indents.remove(indents.size()-1); stack.remove(stack.size()-1); }
            int colon = trimmed.indexOf(':');
            if (colon <= 0) continue;
            String key = trimmed.substring(0, colon).trim();
            String val = trimmed.substring(colon+1).trim();
            if (val.isEmpty()) { stack.add(key); indents.add(Integer.valueOf(indent)); continue; }
            String full = joinPath(stack, key);
            out.put(full, unquote(val));
        }
        return out;
    }

    private static String toYaml(Map<String,String> values) {
        Map<String,Object> tree = unflatten(values);
        StringBuilder sb = new StringBuilder();
        yamlObj(tree, 0, sb);
        return sb.toString();
    }
    @SuppressWarnings("unchecked")
    private static void yamlObj(Map<String,Object> map, int indent, StringBuilder sb){
        String pad = pad(indent);
        for (Map.Entry<String,Object> e : map.entrySet()) {
            sb.append(pad).append(e.getKey()).append(':');
            Object v = e.getValue();
            if (v instanceof Map) { sb.append('\n'); yamlObj((Map<String,Object>) v, indent+1, sb); }
            else sb.append(' ').append(yamlScalar(String.valueOf(v))).append('\n');
        }
    }
    private static String yamlScalar(String v){ if(v==null) return "''"; String t=v.trim(); if(t.matches("-?\\d+(\\.\\d+)?")||"true".equalsIgnoreCase(t)||"false".equalsIgnoreCase(t)) return t; if(v.contains(":")||v.contains("#")||v.contains("\n")) return '"' + jsonEsc(v) + '"'; return v; }

    private static Map<String,String> parseToml(String text) {
        Map<String,String> out = new LinkedHashMap<String,String>();
        String section = "";
        for (String raw : text.split("\\r?\\n")) {
            if (raw == null) continue;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("[") && line.endsWith("]")) { section = line.substring(1, line.length()-1).trim(); continue; }
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String key = line.substring(0, eq).trim();
            String val = unquote(line.substring(eq+1).trim());
            String full = section.isEmpty()?key:(section+"."+key);
            out.put(full, val);
        }
        return out;
    }

    private static String toToml(Map<String,String> values) {
        Map<String,Object> tree = unflatten(values);
        StringBuilder sb = new StringBuilder();
        // root scalars
        for (Map.Entry<String,Object> e : tree.entrySet()) {
            if (!(e.getValue() instanceof Map)) sb.append(e.getKey()).append(" = ").append(tomlScalar(String.valueOf(e.getValue()))).append('\n');
        }
        // sections
        for (Map.Entry<String,Object> e : tree.entrySet()) {
            if (e.getValue() instanceof Map) writeTomlSection(e.getKey(), (Map<String,Object>) e.getValue(), sb);
        }
        return sb.toString();
    }
    @SuppressWarnings("unchecked")
    private static void writeTomlSection(String path, Map<String,Object> map, StringBuilder sb) {
        boolean hasScalar=false; for (Object v : map.values()) if (!(v instanceof Map)) { hasScalar=true; break; }
        if (hasScalar) {
            sb.append('\n').append('[').append(path).append(']').append('\n');
            for (Map.Entry<String,Object> e : map.entrySet()) if (!(e.getValue() instanceof Map)) sb.append(e.getKey()).append(" = ").append(tomlScalar(String.valueOf(e.getValue()))).append('\n');
        }
        for (Map.Entry<String,Object> e : map.entrySet()) if (e.getValue() instanceof Map) writeTomlSection(path+"."+e.getKey(), (Map<String,Object>) e.getValue(), sb);
    }
    private static String tomlScalar(String v){ if(v==null) return "\"\""; String t=v.trim(); if(t.matches("-?\\d+(\\.\\d+)?")||"true".equalsIgnoreCase(t)||"false".equalsIgnoreCase(t)) return t; return '"' + jsonEsc(v) + '"'; }

    @SuppressWarnings("unchecked")
    private static Map<String,Object> unflatten(Map<String,String> flat){
        Map<String,Object> root = new LinkedHashMap<String,Object>();
        for (Map.Entry<String,String> e : flat.entrySet()) {
            String key = e.getKey(); if (key==null) continue;
            String[] parts = key.split("\\.");
            Map<String,Object> cur = root;
            for (int i=0;i<parts.length-1;i++) {
                Object next = cur.get(parts[i]);
                if (!(next instanceof Map)) { Map<String,Object> m=new LinkedHashMap<String,Object>(); cur.put(parts[i], m); cur=m; }
                else cur = (Map<String,Object>) next;
            }
            cur.put(parts[parts.length-1], e.getValue());
        }
        return root;
    }

    private static String joinPath(List<String> stack, String key){ if(stack.isEmpty()) return key; StringBuilder sb=new StringBuilder(); for(String p:stack){ if(sb.length()>0) sb.append('.'); sb.append(p);} sb.append('.').append(key); return sb.toString(); }
    private static String unquote(String v){ if(v==null) return null; if((v.startsWith("\"")&&v.endsWith("\""))||(v.startsWith("'")&&v.endsWith("'"))) return v.substring(1,v.length()-1); return v; }
    private static String pad(int n){ StringBuilder sb=new StringBuilder(); for(int i=0;i<n;i++) sb.append("  "); return sb.toString(); }
}
