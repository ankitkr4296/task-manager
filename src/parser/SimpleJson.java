package parser;

import java.util.LinkedHashMap;
import java.util.Map;

/** JSON helpers for flat model output and provider responses. */
public final class SimpleJson {
    private SimpleJson() {}

    /** Accepts one complete flat object with string or null values. */
    public static Map<String, String> parseFlat(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Reply is null");
        }
        Reader reader = new Reader(stripFences(text));
        reader.expect('{');
        Map<String, String> fields = new LinkedHashMap<>();
        reader.skipWhitespace();
        if (reader.peek() != '}') {
            while (true) {
                reader.skipWhitespace();
                String key = reader.readString();
                if (fields.containsKey(key)) {
                    throw new IllegalArgumentException("Duplicate field");
                }
                reader.skipWhitespace();
                reader.expect(':');
                reader.skipWhitespace();
                String value = null;
                if (reader.peek() == '"') {
                    value = reader.readString();
                } else {
                    for (char character : "null".toCharArray()) {
                        reader.expect(character);
                    }
                }
                fields.put(key, value);
                reader.skipWhitespace();
                if (reader.peek() != ',') {
                    break;
                }
                reader.expect(',');
            }
        }
        reader.expect('}');
        reader.skipWhitespace();
        if (reader.pos != reader.s.length()) {
            throw new IllegalArgumentException("Unexpected content after object");
        }
        return fields;
    }

    public static String firstStringValue(String json, String key) {
        Reader r = new Reader(json);
        while (r.pos < r.s.length()) {
            if (r.s.charAt(r.pos) != '"') {
                r.pos++;
                continue;
            }
            String candidate = r.readString();
            r.skipWhitespace();
            if (r.pos < r.s.length() && r.s.charAt(r.pos) == ':' && candidate.equals(key)) {
                r.pos++;
                r.skipWhitespace();
                if (r.pos < r.s.length() && r.s.charAt(r.pos) == '"') {
                    return r.readString();
                }
            }
        }
        return null;
    }

    public static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append("\"").toString();
    }

    private static String stripFences(String text) {
        String t = text.trim();
        if (t.startsWith("```json\n") || t.startsWith("```\n")) {
            int closing = t.lastIndexOf("\n```");
            if (closing > t.indexOf('\n') && closing == t.length() - 4) {
                return t.substring(t.indexOf('\n') + 1, closing).trim();
            }
        }
        return t.trim();
    }

    /** Walks through the text one character at a time. */
    private static final class Reader {
        final String s;
        int pos = 0;

        Reader(String s) {
            this.s = s;
        }

        char peek() {
            if (pos >= s.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            return s.charAt(pos);
        }

        void skipWhitespace() {
            while (pos < s.length() && " \t\r\n".indexOf(s.charAt(pos)) >= 0) {
                pos++;
            }
        }

        void expect(char c) {
            if (peek() != c) {
                throw new IllegalArgumentException("Expected '" + c + "' at position " + pos);
            }
            pos++;
        }

        /** Positioned on an opening quote; returns the unescaped text and moves past the closing quote. */
        String readString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = peek();
                pos++;
                if (c == '"') {
                    return sb.toString();
                }
                if (c != '\\') {
                    if (c < 0x20) {
                        throw new IllegalArgumentException("Unescaped control character");
                    }
                    sb.append(c);
                    continue;
                }
                char e = peek();
                pos++;
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'u' -> {
                        if (pos + 4 > s.length()) {
                            throw new IllegalArgumentException("Bad \\u escape");
                        }
                        String digits = s.substring(pos, pos + 4);
                        if (!digits.matches("[0-9a-fA-F]{4}")) {
                            throw new IllegalArgumentException("Bad Unicode escape");
                        }
                        try {
                            sb.append((char) Integer.parseInt(digits, 16));
                        } catch (NumberFormatException ex) {
                            throw new IllegalArgumentException("Bad \\u escape");
                        }
                        pos += 4;
                    }
                    case '"', '\\', '/' -> sb.append(e);
                    default -> throw new IllegalArgumentException("Invalid JSON escape");
                }
            }
        }

    }
}
