package ru.pml.core.data.v1;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class MiniJson {
    private MiniJson() {}

    static String stringify(Object v) {
        StringBuilder sb = new StringBuilder();
        write(v, sb);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void write(Object v, StringBuilder sb) {
        if (v == null) { sb.append("null"); return; }
        if (v instanceof String) { quote((String) v, sb); return; }
        if (v instanceof Boolean) { sb.append(((Boolean) v).booleanValue() ? "true" : "false"); return; }
        if (v instanceof Number) {
            if (v instanceof Double || v instanceof Float) {
                double d = ((Number) v).doubleValue();
                if (Double.isNaN(d) || Double.isInfinite(d)) sb.append('0'); else sb.append(trimDouble(d));
            } else {
                sb.append(String.valueOf(v));
            }
            return;
        }
        if (v instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(e.getKey(), sb); sb.append(':'); write(e.getValue(), sb);
            }
            sb.append('}');
            return;
        }
        if (v instanceof List) {
            sb.append('[');
            boolean first = true;
            for (Object o : (List<Object>) v) { if (!first) sb.append(','); first = false; write(o, sb); }
            sb.append(']');
            return;
        }
        quote(String.valueOf(v), sb);
    }

    private static String trimDouble(double d) {
        String s = Double.toString(d);
        if (s.endsWith(".0")) return s.substring(0, s.length() - 2);
        return s;
    }

    private static void quote(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    static Object parse(String s) {
        if (s == null) throw new IllegalArgumentException("json is null");
        Parser p = new Parser(s);
        Object v = p.readValue();
        p.skipWs();
        if (!p.eof()) throw new IllegalArgumentException("Trailing JSON at " + p.i);
        return v;
    }

    private static final class Parser {
        final String s; int i;
        Parser(String s) { this.s = s; }
        boolean eof() { return i >= s.length(); }
        void skipWs() { while (i < s.length()) { char c = s.charAt(i); if (c==' '||c=='\n'||c=='\r'||c=='\t') i++; else break; } }
        char peek() { skipWs(); return eof() ? 0 : s.charAt(i); }
        Object readValue() {
            skipWs(); if (eof()) throw err("Unexpected end");
            char c = s.charAt(i);
            if (c == '"') return readString();
            if (c == '{') return readObject();
            if (c == '[') return readArray();
            if (c == 't') return readLiteral("true", Boolean.TRUE);
            if (c == 'f') return readLiteral("false", Boolean.FALSE);
            if (c == 'n') return readLiteral("null", null);
            if (c == '-' || (c >= '0' && c <= '9')) return readNumber();
            throw err("Unexpected char '" + c + "'");
        }
        String readString() {
            if (s.charAt(i) != '"') throw err("Expected string");
            i++; StringBuilder sb = new StringBuilder();
            while (!eof()) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (eof()) throw err("Bad escape");
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (i + 4 > s.length()) throw err("Bad unicode escape");
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                        default: throw err("Bad escape \\" + e);
                    }
                } else sb.append(c);
            }
            throw err("Unterminated string");
        }
        Map<String, Object> readObject() {
            expect('{'); LinkedHashMap<String, Object> m = new LinkedHashMap<String, Object>(); skipWs();
            if (peek() == '}') { i++; return m; }
            while (true) {
                skipWs(); String k = readString(); skipWs(); expect(':'); Object v = readValue(); m.put(k, v); skipWs();
                char c = peek();
                if (c == ',') { i++; continue; }
                if (c == '}') { i++; break; }
                throw err("Expected , or }");
            }
            return m;
        }
        List<Object> readArray() {
            expect('['); ArrayList<Object> a = new ArrayList<Object>(); skipWs();
            if (peek() == ']') { i++; return a; }
            while (true) {
                a.add(readValue()); skipWs(); char c = peek();
                if (c == ',') { i++; continue; }
                if (c == ']') { i++; break; }
                throw err("Expected , or ]");
            }
            return a;
        }
        Object readLiteral(String lit, Object val) { if (s.startsWith(lit, i)) { i += lit.length(); return val; } throw err("Expected " + lit); }
        Number readNumber() {
            int start = i; if (s.charAt(i) == '-') i++;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            boolean frac = false;
            if (i < s.length() && s.charAt(i) == '.') { frac = true; i++; while (i < s.length() && Character.isDigit(s.charAt(i))) i++; }
            if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) { frac = true; i++; if (i < s.length() && (s.charAt(i)=='+'||s.charAt(i)=='-')) i++; while (i < s.length() && Character.isDigit(s.charAt(i))) i++; }
            String n = s.substring(start, i);
            try {
                if (!frac) {
                    long l = Long.parseLong(n);
                    if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return Integer.valueOf((int) l);
                    return Long.valueOf(l);
                }
            } catch (NumberFormatException ignored) {}
            return Double.valueOf(Double.parseDouble(n));
        }
        void expect(char c) { skipWs(); if (eof() || s.charAt(i) != c) throw err("Expected '" + c + "'"); i++; }
        IllegalArgumentException err(String msg) { return new IllegalArgumentException(msg + " at " + i); }
    }
}
