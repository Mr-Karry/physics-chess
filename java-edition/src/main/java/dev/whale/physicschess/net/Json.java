package dev.whale.physicschess.net;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 极小的 JSON 读写工具。
 *
 * <p>为什么不用 Gson / Jackson：局域网协议只需要「一层扁平对象 + 字符串 / 数字 / 布尔」，
 * 引一整套 JSON 库会让这个作业多出一堆下载依赖；写死成自带实现，整个项目零第三方依赖，
 * 有 JDK 就能编译运行。</p>
 */
public final class Json {

    private Json() {
    }

    /** 把字符串包成合法的 JSON 字符串字面量（带引号）。 */
    public static String quote(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                default:
                    if (ch < ' ') {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private static String encode(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String) {
            return quote((String) value);
        }
        if (value instanceof Boolean) {
            return ((Boolean) value) ? "true" : "false";
        }
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return value.toString();
        }
        if (value instanceof Float || value instanceof Double) {
            return formatNumber(((Number) value).doubleValue());
        }
        return quote(value.toString());
    }

    private static String formatNumber(double d) {
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            return "0";
        }
        long asLong = (long) d;
        return asLong == d ? Long.toString(asLong) : Double.toString(d);
    }

    /**
     * 拼一个 JSON 对象：{@code Json.obj("t", "shot", "dx", 1.5, "dy", -2.0)}。
     * 参数必须成对出现（key 是 String）。
     */
    public static String obj(Object... pairs) {
        if (pairs.length % 2 != 0) {
            throw new IllegalArgumentException("pairs must be key/value pairs");
        }
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < pairs.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(quote(String.valueOf(pairs[i]))).append(':').append(encode(pairs[i + 1]));
        }
        sb.append('}');
        return sb.toString();
    }

    /**
     * 解析一个 JSON 对象。解析失败返回 null（局域网里遇到半包 / 乱包就当没收到）。
     * 支持对象 / 数组 / 字符串 / 数字 / 布尔 / null，够协议用了。
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parse(String text) {
        if (text == null) {
            return null;
        }
        try {
            Parser parser = new Parser(text.trim());
            Object value = parser.readValue();
            if (value instanceof Map) {
                return (Map<String, Object>) value;
            }
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static String str(Map<String, Object> map, String key, String defaultValue) {
        Object v = map == null ? null : map.get(key);
        return v instanceof String ? (String) v : defaultValue;
    }

    public static String str(Map<String, Object> map, String key) {
        return str(map, key, "");
    }

    public static int intVal(Map<String, Object> map, String key, int defaultValue) {
        Object v = map == null ? null : map.get(key);
        return v instanceof Number ? ((Number) v).intValue() : defaultValue;
    }

    public static int intVal(Map<String, Object> map, String key) {
        return intVal(map, key, 0);
    }

    public static double dbl(Map<String, Object> map, String key, double defaultValue) {
        Object v = map == null ? null : map.get(key);
        return v instanceof Number ? ((Number) v).doubleValue() : defaultValue;
    }

    public static double dbl(Map<String, Object> map, String key) {
        return dbl(map, key, 0.0);
    }

    public static boolean bool(Map<String, Object> map, String key, boolean defaultValue) {
        Object v = map == null ? null : map.get(key);
        return v instanceof Boolean ? (Boolean) v : defaultValue;
    }

    public static boolean bool(Map<String, Object> map, String key) {
        return bool(map, key, false);
    }

    private static final class Parser {
        private final String s;
        private int i = 0;

        Parser(String s) {
            this.s = s;
        }

        Object readValue() {
            skipWs();
            if (i >= s.length()) {
                throw new IllegalStateException("eof");
            }
            char c = s.charAt(i);
            if (c == '{') {
                return readObject();
            }
            if (c == '[') {
                return readArray();
            }
            if (c == '"') {
                return readString();
            }
            if (c == 't') {
                return literal("true");
            }
            if (c == 'f') {
                return literal("false");
            }
            if (c == 'n') {
                return literal("null");
            }
            if (c == '-' || (c >= '0' && c <= '9')) {
                return readNumber();
            }
            throw new IllegalStateException("unexpected " + c + " at " + i);
        }

        private Object literal(String word) {
            if (!s.startsWith(word, i)) {
                throw new IllegalStateException("bad literal at " + i);
            }
            i += word.length();
            if (word.equals("true")) {
                return Boolean.TRUE;
            }
            if (word.equals("false")) {
                return Boolean.FALSE;
            }
            return null;
        }

        private Map<String, Object> readObject() {
            Map<String, Object> out = new LinkedHashMap<>();
            i++; // {
            skipWs();
            if (i < s.length() && s.charAt(i) == '}') {
                i++;
                return out;
            }
            while (true) {
                skipWs();
                String key = readString();
                skipWs();
                expect(':');
                out.put(key, readValue());
                skipWs();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                expect('}');
                return out;
            }
        }

        private List<Object> readArray() {
            List<Object> out = new ArrayList<>();
            i++; // [
            skipWs();
            if (i < s.length() && s.charAt(i) == ']') {
                i++;
                return out;
            }
            while (true) {
                out.add(readValue());
                skipWs();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                expect(']');
                return out;
            }
        }

        private String readString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (i >= s.length()) {
                        throw new IllegalStateException("bad escape");
                    }
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (i + 4 > s.length()) {
                                throw new IllegalStateException("bad unicode escape");
                            }
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default:
                            throw new IllegalStateException("bad escape");
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalStateException("unterminated string");
        }

        private Double readNumber() {
            int start = i;
            if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) {
                i++;
            }
            while (i < s.length()) {
                char c = s.charAt(i);
                if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '-' || c == '+') {
                    i++;
                } else {
                    break;
                }
            }
            return Double.valueOf(s.substring(start, i));
        }

        private void expect(char c) {
            if (i >= s.length() || s.charAt(i) != c) {
                throw new IllegalStateException("expected " + c + " at " + i);
            }
            i++;
        }

        private void skipWs() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }
    }
}
