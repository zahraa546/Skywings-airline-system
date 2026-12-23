package airlinesystem.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal general-purpose JSON parser (object/array/string/number/boolean/
 * null) - just enough to safely navigate a Gemini API response without
 * fragile string-searching for keys. Not a full-spec parser, but handles
 * standard JSON correctly, including escapes and Unicode surrogate pairs.
 *
 * Shared by any code in this project that talks to Gemini (currently just
 * PassportOcrService).
 */
public final class MiniJson {

    private final String s;
    private int pos;

    private MiniJson(String s) { this.s = s; }

    public static Object parse(String json) {
        MiniJson p = new MiniJson(json);
        p.skipWhitespace();
        return p.parseValue();
    }

    /** Navigates a parsed JSON tree (nested Map/List) by a path of String keys and/or int indices. Returns null if any step is missing. */
    @SuppressWarnings("unchecked")
    public static Object dig(Object node, Object... path) {
        Object current = node;
        for (Object step : path) {
            if (current == null) return null;
            if (step instanceof String && current instanceof Map) {
                current = ((Map<String, Object>) current).get(step);
            } else if (step instanceof Integer && current instanceof List) {
                List<Object> list = (List<Object>) current;
                int idx = (Integer) step;
                current = (idx >= 0 && idx < list.size()) ? list.get(idx) : null;
            } else {
                return null;
            }
        }
        return current;
    }

    public static String digString(Object node, Object... path) {
        Object value = dig(node, path);
        return value instanceof String ? (String) value : null;
    }

    /**
     * Pulls out the real answer text from a Gemini response's
     * candidates[0].content.parts, concatenating every part's text EXCEPT
     * ones marked as internal "thought" reasoning (thought: true) - those
     * are the model's own scratch-work, not the answer meant for the caller.
     */
    @SuppressWarnings("unchecked")
    public static String extractFirstText(Object parsed) {
        Object partsObj = dig(parsed, "candidates", 0, "content", "parts");
        if (!(partsObj instanceof List)) return null;

        StringBuilder sb = new StringBuilder();
        for (Object partObj : (List<Object>) partsObj) {
            if (!(partObj instanceof Map)) continue;
            Map<String, Object> part = (Map<String, Object>) partObj;
            Object isThought = part.get("thought");
            if (Boolean.TRUE.equals(isThought)) continue; // skip internal reasoning
            Object text = part.get("text");
            if (text instanceof String) {
                sb.append((String) text);
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private Object parseValue() {
        skipWhitespace();
        if (pos >= s.length()) return null;
        char c = s.charAt(pos);
        switch (c) {
            case '{': return parseObject();
            case '[': return parseArray();
            case '"': return parseString();
            case 't': pos += 4; return Boolean.TRUE;   // true
            case 'f': pos += 5; return Boolean.FALSE;  // false
            case 'n': pos += 4; return null;           // null
            default: return parseNumber();
        }
    }

    private Map<String, Object> parseObject() {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++; // {
        skipWhitespace();
        if (pos < s.length() && s.charAt(pos) == '}') { pos++; return map; }
        while (true) {
            skipWhitespace();
            String key = parseString();
            skipWhitespace();
            pos++; // :
            Object value = parseValue();
            map.put(key, value);
            skipWhitespace();
            if (pos < s.length() && s.charAt(pos) == ',') { pos++; continue; }
            break;
        }
        skipWhitespace();
        if (pos < s.length() && s.charAt(pos) == '}') pos++;
        return map;
    }

    private List<Object> parseArray() {
        List<Object> list = new ArrayList<>();
        pos++; // [
        skipWhitespace();
        if (pos < s.length() && s.charAt(pos) == ']') { pos++; return list; }
        while (true) {
            Object value = parseValue();
            list.add(value);
            skipWhitespace();
            if (pos < s.length() && s.charAt(pos) == ',') { pos++; continue; }
            break;
        }
        skipWhitespace();
        if (pos < s.length() && s.charAt(pos) == ']') pos++;
        return list;
    }

    private String parseString() {
        StringBuilder sb = new StringBuilder();
        pos++; // opening quote
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '"') { pos++; break; }
            if (c == '\\' && pos + 1 < s.length()) {
                char next = s.charAt(pos + 1);
                switch (next) {
                    case '"': sb.append('"'); pos += 2; break;
                    case '\\': sb.append('\\'); pos += 2; break;
                    case '/': sb.append('/'); pos += 2; break;
                    case 'n': sb.append('\n'); pos += 2; break;
                    case 'r': sb.append('\r'); pos += 2; break;
                    case 't': sb.append('\t'); pos += 2; break;
                    case 'b': sb.append('\b'); pos += 2; break;
                    case 'f': sb.append('\f'); pos += 2; break;
                    case 'u':
                        if (pos + 5 < s.length()) {
                            String hex = s.substring(pos + 2, pos + 6);
                            sb.append((char) Integer.parseInt(hex, 16));
                            pos += 6;
                        } else {
                            pos += 2;
                        }
                        break;
                    default: sb.append(next); pos += 2;
                }
            } else {
                sb.append(c);
                pos++;
            }
        }
        return sb.toString();
    }

    private Object parseNumber() {
        int start = pos;
        while (pos < s.length() && "+-0123456789.eE".indexOf(s.charAt(pos)) >= 0) pos++;
        String numStr = s.substring(start, pos);
        try {
            if (numStr.contains(".") || numStr.toLowerCase().contains("e")) {
                return Double.parseDouble(numStr);
            }
            return Long.parseLong(numStr);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void skipWhitespace() {
        while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
    }
}