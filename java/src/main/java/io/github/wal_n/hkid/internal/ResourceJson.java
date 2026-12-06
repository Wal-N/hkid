package io.github.wal_n.hkid.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Strict RFC 8259 UTF-8 JSON reader and schema helper for bundled reference data.
 *
 * <p>This is an internal API. It rejects duplicate object keys, trailing commas,
 * trailing content, comments, non-RFC whitespace, unpaired surrogates, and
 * malformed UTF-8 sequences.</p>
 */
public final class ResourceJson {
    private static final int MAX_DEPTH = 128;
    private static final Pattern CANONICAL_INTEGER_PATTERN = Pattern.compile("0|-?[1-9][0-9]*");

    private ResourceJson() {
        throw new AssertionError("ResourceJson cannot be instantiated");
    }

    /**
     * Strictly parses a bundled UTF-8 JSON resource whose root is an object.
     *
     * @param resourceName classpath-relative JSON resource name
     * @return the parsed root object
     * @throws IllegalArgumentException if the resource name is null or blank
     * @throws IllegalStateException if the resource is missing, malformed, unreadable,
     *         or does not contain an object root
     */
    public static Map<String, Object> readObject(String resourceName) {
        if (resourceName == null || resourceName.trim().isEmpty()) {
            throw new IllegalArgumentException("JSON resource name cannot be empty");
        }

        InputStream inputStream = ResourceJson.class.getResourceAsStream("/" + resourceName);
        if (inputStream == null) {
            throw new IllegalStateException("JSON resource not found: " + resourceName);
        }

        String content = readStrictUtf8(inputStream, resourceName);
        return parseObject(content, resourceName);
    }

    /**
     * Strictly parses a JSON string whose root is an object.
     *
     * @param json JSON text to parse
     * @return the parsed root object
     * @throws IllegalArgumentException if {@code json} is null
     * @throws IllegalStateException if the JSON is malformed or its root is not an object
     */
    public static Map<String, Object> parseObject(String json) {
        if (json == null) {
            throw new IllegalArgumentException("JSON input cannot be null");
        }
        return parseObject(json, "JSON input");
    }

    /**
     * Strictly parses a single RFC 8259 JSON value.
     *
     * @param json JSON text to parse
     * @return the parsed JSON value ({@link Map}, {@link List}, {@link String},
     *         {@link Boolean}, internal number token, or {@code null})
     * @throws IllegalArgumentException if {@code json} is null
     * @throws IllegalStateException if the JSON is malformed or has trailing content
     */
    public static Object parse(String json) {
        if (json == null) {
            throw new IllegalArgumentException("JSON input cannot be null");
        }
        return new Parser(json, "JSON input").parseDocument();
    }

    /**
     * Requires an object to contain exactly the supplied keys.
     *
     * @param object object whose keys are validated
     * @param context human-readable location included in error messages
     * @param expectedKeys complete set of required key names
     * @throws IllegalArgumentException if {@code object} or {@code expectedKeys} is null,
     *         or {@code expectedKeys} contains null or duplicates
     * @throws IllegalStateException if a required key is missing or an extra key is present
     */
    public static void requireExactKeys(Map<String, Object> object, String context, String... expectedKeys) {
        if (object == null) {
            throw new IllegalArgumentException("JSON object cannot be null");
        }
        if (expectedKeys == null) {
            throw new IllegalArgumentException("Expected JSON keys cannot be null");
        }

        Set<String> expected = new HashSet<>(Arrays.asList(expectedKeys));
        if (expected.contains(null)) {
            throw new IllegalArgumentException("Expected JSON keys cannot contain null");
        }
        if (expected.size() != expectedKeys.length) {
            throw new IllegalArgumentException("Expected JSON keys contain duplicates");
        }

        for (String key : object.keySet()) {
            if (!expected.contains(key)) {
                throw new IllegalStateException("Unexpected field " + key + " in " + context);
            }
        }
        for (String expectedKey : expectedKeys) {
            if (!object.containsKey(expectedKey)) {
                throw new IllegalStateException("Missing field " + expectedKey + " in " + context);
            }
        }
    }

    /**
     * Reads a required, non-null object field.
     *
     * @param parent object containing the field
     * @param name field name
     * @param context human-readable location included in error messages
     * @return the object field value
     * @throws IllegalStateException if the field is missing, null, or not an object
     */
    public static Map<String, Object> requireObject(Map<String, Object> parent, String name, String context) {
        Object element = requireNonNull(parent, name, context);
        if (!(element instanceof Map<?, ?>)) {
            throw wrongType(name, context, "an object");
        }
        return asObjectMap(element);
    }

    /**
     * Reads a required field that may contain either an object or JSON null.
     *
     * @param parent object containing the field
     * @param name field name
     * @param context human-readable location included in error messages
     * @return the object field value, or {@code null} for JSON null
     * @throws IllegalStateException if the field is missing or has another type
     */
    public static Map<String, Object> requireNullableObject(Map<String, Object> parent, String name, String context) {
        Object element = requirePresent(parent, name, context);
        if (element == null) {
            return null;
        }
        if (!(element instanceof Map<?, ?>)) {
            throw wrongType(name, context, "an object or null");
        }
        return asObjectMap(element);
    }

    /**
     * Reads a JSON array element that must be an object.
     *
     * @param array parsed JSON array
     * @param index element index
     * @param context human-readable location included in error messages
     * @return the object element
     * @throws IllegalArgumentException if {@code array} is null
     * @throws IllegalStateException if the element is null or not an object
     */
    public static Map<String, Object> requireObjectElement(List<Object> array, int index, String context) {
        if (array == null) {
            throw new IllegalArgumentException("JSON array cannot be null");
        }
        Object element = array.get(index);
        if (!(element instanceof Map<?, ?>)) {
            throw new IllegalStateException(context + " must be an object");
        }
        return asObjectMap(element);
    }

    /**
     * Reads a required, non-null array field.
     *
     * @param parent object containing the field
     * @param name field name
     * @param context human-readable location included in error messages
     * @return the array field value
     * @throws IllegalStateException if the field is missing, null, or not an array
     */
    public static List<Object> requireArray(Map<String, Object> parent, String name, String context) {
        Object element = requireNonNull(parent, name, context);
        if (!(element instanceof List<?>)) {
            throw wrongType(name, context, "an array");
        }
        return asObjectList(element);
    }

    /**
     * Reads a required, non-null string field.
     *
     * @param parent object containing the field
     * @param name field name
     * @param context human-readable location included in error messages
     * @return the string field value
     * @throws IllegalStateException if the field is missing, null, or not a string
     */
    public static String requireString(Map<String, Object> parent, String name, String context) {
        Object element = requireNonNull(parent, name, context);
        if (!(element instanceof String)) {
            throw wrongType(name, context, "a string");
        }
        return (String) element;
    }

    /**
     * Reads a required field that may contain either a string or JSON null.
     *
     * @param parent object containing the field
     * @param name field name
     * @param context human-readable location included in error messages
     * @return the string field value, or {@code null} for JSON null
     * @throws IllegalStateException if the field is missing or has another type
     */
    public static String requireNullableString(Map<String, Object> parent, String name, String context) {
        Object element = requirePresent(parent, name, context);
        if (element == null) {
            return null;
        }
        if (!(element instanceof String)) {
            throw wrongType(name, context, "a string or null");
        }
        return (String) element;
    }

    /**
     * Reads a required integer field in canonical decimal notation.
     *
     * @param parent object containing the field
     * @param name field name
     * @param context human-readable location included in error messages
     * @return the integer field value
     * @throws IllegalStateException if the field is missing, null, not an integer,
     *         or outside the {@code int} range
     */
    public static int requireInteger(Map<String, Object> parent, String name, String context) {
        Object element = requireNonNull(parent, name, context);
        if (element instanceof Integer) {
            return (Integer) element;
        }
        if (!(element instanceof JsonNumber)) {
            throw wrongType(name, context, "an integer");
        }

        String value = ((JsonNumber) element).raw;
        if (!CANONICAL_INTEGER_PATTERN.matcher(value).matches()) {
            throw wrongType(name, context, "an integer");
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException(
                    "Integer field " + name + " is out of range in " + context, e);
        }
    }

    /**
     * Reads a required, non-null boolean field.
     *
     * @param parent object containing the field
     * @param name field name
     * @param context human-readable location included in error messages
     * @return the boolean field value
     * @throws IllegalStateException if the field is missing, null, or not a boolean
     */
    public static boolean requireBoolean(Map<String, Object> parent, String name, String context) {
        Object element = requireNonNull(parent, name, context);
        if (!(element instanceof Boolean)) {
            throw wrongType(name, context, "a boolean");
        }
        return (Boolean) element;
    }

    private static Map<String, Object> parseObject(String json, String sourceName) {
        Object root = new Parser(json, sourceName).parseDocument();
        if (!(root instanceof Map<?, ?>)) {
            throw new IllegalStateException("JSON root must be an object in " + sourceName);
        }
        return asObjectMap(root);
    }

    static String readStrictUtf8(InputStream inputStream, String resourceName) {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        StringBuilder content = new StringBuilder();
        char[] buffer = new char[4096];
        try (Reader reader = new InputStreamReader(inputStream, decoder)) {
            int read;
            while ((read = reader.read(buffer)) != -1) {
                content.append(buffer, 0, read);
            }
            return content.toString();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load JSON resource: " + resourceName, e);
        }
    }

    private static Object requireNonNull(Map<String, Object> parent, String name, String context) {
        Object element = requirePresent(parent, name, context);
        if (element == null) {
            throw wrongType(name, context, "a non-null value");
        }
        return element;
    }

    private static Object requirePresent(Map<String, Object> parent, String name, String context) {
        if (parent == null) {
            throw new IllegalArgumentException("JSON object cannot be null");
        }
        if (name == null) {
            throw new IllegalArgumentException("JSON field name cannot be null");
        }
        if (!parent.containsKey(name)) {
            throw new IllegalStateException("Missing field " + name + " in " + context);
        }
        return parent.get(name);
    }

    private static IllegalStateException wrongType(String name, String context, String expectedType) {
        return new IllegalStateException(
                "Field " + name + " must be " + expectedType + " in " + context);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObjectMap(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asObjectList(Object value) {
        return (List<Object>) value;
    }

    private static final class JsonNumber {
        private final String raw;

        private JsonNumber(String raw) {
            this.raw = raw;
        }

        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof JsonNumber && raw.equals(((JsonNumber) other).raw));
        }

        @Override
        public int hashCode() {
            return raw.hashCode();
        }

        @Override
        public String toString() {
            return raw;
        }
    }

    private static final class Parser {
        private final String input;
        private final String sourceName;
        private int index;
        private int depth;

        private Parser(String input, String sourceName) {
            this.input = input;
            this.sourceName = sourceName;
        }

        private Object parseDocument() {
            skipWhitespace();
            if (index >= input.length()) {
                throw syntaxError("Unexpected end of JSON input");
            }
            Object root = parseValue();
            skipWhitespace();
            if (index < input.length()) {
                throw syntaxError("Unexpected trailing data");
            }
            return root;
        }

        private Object parseValue() {
            if (index >= input.length()) {
                throw syntaxError("Expected a JSON value");
            }
            char current = input.charAt(index);
            switch (current) {
                case '{':
                    return parseObject();
                case '[':
                    return parseArray();
                case '"':
                    return parseString();
                case 't':
                    expectLiteral("true");
                    return Boolean.TRUE;
                case 'f':
                    expectLiteral("false");
                    return Boolean.FALSE;
                case 'n':
                    expectLiteral("null");
                    return null;
                default:
                    if (current == '-' || isAsciiDigit(current)) {
                        return parseNumber();
                    }
                    throw syntaxError("Unexpected character");
            }
        }

        private Map<String, Object> parseObject() {
            enterContainer();
            index++; // '{'
            skipWhitespace();
            Map<String, Object> object = new LinkedHashMap<>();
            if (peek('}')) {
                index++;
                depth--;
                return object;
            }
            while (true) {
                if (!peek('"')) {
                    throw syntaxError("Expected quoted field name");
                }
                int keyOffset = index;
                String key = parseString();
                if (object.containsKey(key)) {
                    throw new IllegalStateException(
                            "Duplicate JSON field " + key + " in " + sourceName + " at offset " + keyOffset);
                }
                skipWhitespace();
                if (!peek(':')) {
                    throw syntaxError("Expected ':' after field name");
                }
                index++;
                skipWhitespace();
                Object value = parseValue();
                object.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    skipWhitespace();
                } else if (peek('}')) {
                    index++;
                    depth--;
                    return object;
                } else {
                    throw syntaxError("Expected ',' or '}' in object");
                }
            }
        }

        private List<Object> parseArray() {
            enterContainer();
            index++; // '['
            skipWhitespace();
            List<Object> array = new ArrayList<>();
            if (peek(']')) {
                index++;
                depth--;
                return array;
            }
            while (true) {
                array.add(parseValue());
                skipWhitespace();
                if (peek(',')) {
                    index++;
                    skipWhitespace();
                } else if (peek(']')) {
                    index++;
                    depth--;
                    return array;
                } else {
                    throw syntaxError("Expected ',' or ']' in array");
                }
            }
        }

        private String parseString() {
            index++; // '"'
            StringBuilder value = new StringBuilder();
            while (index < input.length()) {
                char current = input.charAt(index++);
                if (current == '"') {
                    return value.toString();
                }
                if (current == '\\') {
                    if (index >= input.length()) {
                        throw syntaxError("Unterminated escape sequence");
                    }
                    char escaped = input.charAt(index++);
                    switch (escaped) {
                        case '"':
                        case '\\':
                        case '/':
                            value.append(escaped);
                            break;
                        case 'b':
                            value.append('\b');
                            break;
                        case 'f':
                            value.append('\f');
                            break;
                        case 'n':
                            value.append('\n');
                            break;
                        case 'r':
                            value.append('\r');
                            break;
                        case 't':
                            value.append('\t');
                            break;
                        case 'u':
                            appendUnicodeEscape(value);
                            break;
                        default:
                            throw syntaxError("Invalid escape sequence");
                    }
                } else if (current < 0x20) {
                    throw syntaxError("Unescaped control character in string");
                } else if (Character.isHighSurrogate(current)) {
                    if (index >= input.length() || !Character.isLowSurrogate(input.charAt(index))) {
                        throw syntaxError("Unpaired high surrogate in string");
                    }
                    value.append(current).append(input.charAt(index++));
                } else if (Character.isLowSurrogate(current)) {
                    throw syntaxError("Unpaired low surrogate in string");
                } else {
                    value.append(current);
                }
            }
            throw syntaxError("Unterminated JSON string");
        }

        private void appendUnicodeEscape(StringBuilder value) {
            char codeUnit = parseHex4();
            if (Character.isHighSurrogate(codeUnit)) {
                if (index + 6 > input.length()
                        || input.charAt(index) != '\\'
                        || input.charAt(index + 1) != 'u') {
                    throw syntaxError("Unpaired high surrogate in string");
                }
                index += 2;
                char lowSurrogate = parseHex4();
                if (!Character.isLowSurrogate(lowSurrogate)) {
                    throw syntaxError("Unpaired high surrogate in string");
                }
                value.append(codeUnit).append(lowSurrogate);
            } else if (Character.isLowSurrogate(codeUnit)) {
                throw syntaxError("Unpaired low surrogate in string");
            } else {
                value.append(codeUnit);
            }
        }

        private char parseHex4() {
            if (index + 4 > input.length()) {
                throw syntaxError("Incomplete Unicode escape");
            }
            int codeUnit = 0;
            for (int i = 0; i < 4; i++) {
                char hex = input.charAt(index++);
                int digit;
                if (hex >= '0' && hex <= '9') {
                    digit = hex - '0';
                } else if (hex >= 'a' && hex <= 'f') {
                    digit = hex - 'a' + 10;
                } else if (hex >= 'A' && hex <= 'F') {
                    digit = hex - 'A' + 10;
                } else {
                    throw syntaxError("Invalid hexadecimal digit in Unicode escape");
                }
                codeUnit = (codeUnit << 4) | digit;
            }
            return (char) codeUnit;
        }

        private JsonNumber parseNumber() {
            int start = index;
            if (peek('-')) {
                index++;
            }
            if (index >= input.length()) {
                throw syntaxError("Expected digit in number");
            }
            char first = input.charAt(index);
            if (first == '0') {
                index++;
                if (index < input.length() && isAsciiDigit(input.charAt(index))) {
                    throw syntaxError("Leading zeros are not allowed in JSON numbers");
                }
            } else if (first >= '1' && first <= '9') {
                index++;
                while (index < input.length() && isAsciiDigit(input.charAt(index))) {
                    index++;
                }
            } else {
                throw syntaxError("Expected digit in number");
            }
            if (peek('.')) {
                index++;
                int fractionStart = index;
                while (index < input.length() && isAsciiDigit(input.charAt(index))) {
                    index++;
                }
                if (index == fractionStart) {
                    throw syntaxError("Expected digit after decimal point");
                }
            }
            if (peek('e') || peek('E')) {
                index++;
                if (peek('+') || peek('-')) {
                    index++;
                }
                int exponentStart = index;
                while (index < input.length() && isAsciiDigit(input.charAt(index))) {
                    index++;
                }
                if (index == exponentStart) {
                    throw syntaxError("Expected digit in exponent");
                }
            }
            return new JsonNumber(input.substring(start, index));
        }

        private void expectLiteral(String literal) {
            if (!input.startsWith(literal, index)) {
                throw syntaxError("Expected '" + literal + "'");
            }
            index += literal.length();
        }

        private void enterContainer() {
            if (++depth > MAX_DEPTH) {
                throw syntaxError("JSON nesting depth exceeds " + MAX_DEPTH);
            }
        }

        private void skipWhitespace() {
            while (index < input.length()) {
                char current = input.charAt(index);
                if (current == ' ' || current == '\t' || current == '\n' || current == '\r') {
                    index++;
                } else {
                    break;
                }
            }
        }

        private boolean peek(char expected) {
            return index < input.length() && input.charAt(index) == expected;
        }

        private IllegalStateException syntaxError(String message) {
            return new IllegalStateException(message + " in " + sourceName + " at offset " + index);
        }

        private static boolean isAsciiDigit(char ch) {
            return ch >= '0' && ch <= '9';
        }
    }
}
