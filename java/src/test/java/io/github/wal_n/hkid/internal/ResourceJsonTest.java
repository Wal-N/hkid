package io.github.wal_n.hkid.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.nio.charset.CharacterCodingException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceJsonTest {
    @ParameterizedTest
    @ValueSource(strings = {
            "invalid-trailing-comma.json",
            "invalid-trailing-content.json",
            "invalid-duplicate-key.json"
    })
    void rejectsInvalidJsonResources(String resource) {
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.readObject(
                        "io/github/wal_n/hkid/internal/" + resource));
    }

    @Test
    void rejectsInvalidArgumentsAndMissingResources() {
        assertThrows(IllegalArgumentException.class, () -> ResourceJson.readObject(null));
        assertThrows(IllegalArgumentException.class, () -> ResourceJson.readObject(""));
        assertThrows(IllegalArgumentException.class, () -> ResourceJson.readObject("   "));
        assertThrows(IllegalStateException.class, () -> ResourceJson.readObject("does/not/exist.json"));
        assertThrows(IllegalArgumentException.class, () -> ResourceJson.parse(null));
        assertThrows(IllegalArgumentException.class, () -> ResourceJson.parseObject(null));
    }

    @Test
    void rejectsMalformedUtf8InResourceString() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> ResourceJson.readObject("io/github/wal_n/hkid/internal/invalid-utf8.json"));
        assertInstanceOf(CharacterCodingException.class, error.getCause());
    }

    @Test
    void rejectsMalformedUtf8ByteStreams() {
        byte[][] invalidUtf8Payloads = {
                {(byte) 0xFF},
                {(byte) 0xC0, (byte) 0xAF},
                {(byte) 0xE2, (byte) 0x82},
                {(byte) 0xED, (byte) 0xA0, (byte) 0x80}
        };
        for (byte[] bytes : invalidUtf8Payloads) {
            assertThrows(
                    IllegalStateException.class,
                    () -> ResourceJson.readStrictUtf8(new ByteArrayInputStream(bytes), "invalid-utf8.json"));
        }
    }

    @Test
    void parsesValidRfc8259ValuesStringsEscapesAndSurrogatePairs() {
        String json = " \t\r\n{\n"
                + "  \"emptyObj\": {},\n"
                + "  \"emptyArr\": [],\n"
                + "  \"\": \"emptyKey\",\n"
                + "  \"flagTrue\": true,\n"
                + "  \"flagFalse\": false,\n"
                + "  \"nothing\": null,\n"
                + "  \"escapes\": \"\\\"\\\\\\/\\b\\f\\n\\r\\t\\u0041\",\n"
                + "  \"surrogatePair\": \"\\uD840\\uDC00\",\n"
                + "  \"rawSupplementary\": \"\uD840\uDC00\",\n"
                + "  \"numbers\": [0, -0, -0.5, 42, -42, 3.14, 1e10, 1E-5, 0.0e+0, 1e00]\n"
                + "}\r\n ";

        Map<String, Object> root = ResourceJson.parseObject(json);

        assertTrue(ResourceJson.requireObject(root, "emptyObj", "test").isEmpty());
        assertTrue(ResourceJson.requireArray(root, "emptyArr", "test").isEmpty());
        assertEquals("emptyKey", ResourceJson.requireString(root, "", "test"));
        assertTrue(ResourceJson.requireBoolean(root, "flagTrue", "test"));
        assertFalse(ResourceJson.requireBoolean(root, "flagFalse", "test"));
        assertNull(ResourceJson.requireNullableObject(root, "nothing", "test"));
        assertNull(ResourceJson.requireNullableString(root, "nothing", "test"));
        assertEquals("\"\\/\b\f\n\r\tA", ResourceJson.requireString(root, "escapes", "test"));
        assertEquals("\uD840\uDC00", ResourceJson.requireString(root, "surrogatePair", "test"));
        assertEquals("\uD840\uDC00", ResourceJson.requireString(root, "rawSupplementary", "test"));
        List<Object> numbers = ResourceJson.requireArray(root, "numbers", "test");
        assertEquals(10, numbers.size());
        assertEquals("-0", numbers.get(1).toString());
        assertEquals("-0.5", numbers.get(2).toString());
        assertEquals("1e00", numbers.get(9).toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   \t\r\n",
            "{",
            "[",
            "{\"a\"}",
            "{\"a\":}",
            "{\"a\":1 \"b\":2}",
            "[1 2]",
            "{\"a\":1,}",
            "[1,]",
            "[,]",
            "{,}",
            "{}{}",
            "123 456",
            "true false",
            "\"a\" \"b\"",
            "{\"a\":1,\"a\":2}",
            "{\"a\":null,\"a\":1}",
            "{\"\":1,\"\":2}",
            "{\"\\u0061\":1,\"a\":2}",
            "{\"nested\":{\"x\":1,\"x\":2}}",
            "// comment\n{}",
            "/* comment */{}",
            "{} // trailing",
            "{'a':1}",
            "{\"a\":'b'}",
            "{a:1}",
            "\uFEFF{}",
            "\f{}",
            "\u000B{}",
            "\u00A0{}",
            "\u3000{}",
            "\"unterminated",
            "\"\n\"",
            "\"\t\"",
            "\"\r\"",
            "\"\u0000\"",
            "\"\u001F\"",
            "\"\\'\"",
            "\"\\x20\"",
            "\"\\a\"",
            "\"\\",
            "\"\\\"",
            "\"\\u123\"",
            "\"\\u123G\"",
            "\"\\u004g\"",
            "\"\\u００４１\"",
            "\"\\uD800\"",
            "\"\\uDC00\"",
            "\"\\uD800a\"",
            "\"\\uD800\\u0041\"",
            "\"\\uD800\\uD800\"",
            "\"\\uDC00\\uD800\"",
            "\"\\uD800\\u12\"",
            "+1",
            "01",
            "-01",
            "00",
            ".5",
            "-.5",
            "1.",
            "1.e2",
            "1e",
            "1e+",
            "1e-",
            "-",
            "1.2.3",
            "0a",
            "NaN",
            "Infinity",
            "-Infinity",
            "0x10",
            "True",
            "FALSE",
            "NULL",
            "undefined"
    })
    void rejectsNonStrictJsonSyntax(String invalidJson) {
        assertThrows(IllegalStateException.class, () -> ResourceJson.parse(invalidJson));
    }

    @Test
    void rejectsRawUnpairedSurrogatesInStrings() {
        assertThrows(IllegalStateException.class, () -> ResourceJson.parse("\"" + '\uD800' + "\""));
        assertThrows(IllegalStateException.class, () -> ResourceJson.parse("\"" + '\uDC00' + "\""));
        assertThrows(IllegalStateException.class, () -> ResourceJson.parse("\"" + '\uD800' + "a\""));
        assertThrows(IllegalStateException.class, () -> ResourceJson.parse("\"" + '\uD800' + "\\uDC00\""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "null", "1", "\"text\"", "true"})
    void rejectsNonObjectRootsInParseObject(String json) {
        assertThrows(IllegalStateException.class, () -> ResourceJson.parseObject(json));
    }

    @Test
    void enforcesMaximumNestingDepth() {
        assertDoesNotThrow(() -> ResourceJson.parse(nestedArrays(128)));
        assertThrows(IllegalStateException.class, () -> ResourceJson.parse(nestedArrays(129)));

        assertDoesNotThrow(() -> ResourceJson.parseObject(nestedObjects(128)));
        assertThrows(IllegalStateException.class, () -> ResourceJson.parseObject(nestedObjects(129)));

        StringBuilder siblings = new StringBuilder("[");
        for (int i = 0; i < 200; i++) {
            if (i > 0) {
                siblings.append(',');
            }
            siblings.append("{}");
        }
        siblings.append(']');
        assertDoesNotThrow(() -> ResourceJson.parse(siblings.toString()));
    }

    @Test
    void validatesKeysAndTypesWithoutCoercion() {
        Map<String, Object> object = ResourceJson.parseObject(
                "{\"schemaVersion\":1,\"name\":\"hkid\",\"enabled\":true,"
                        + "\"nested\":{\"ok\":true},\"nullable\":null,\"entries\":[{\"id\":1},\"bad\"]}");

        ResourceJson.requireExactKeys(
                object, "test object", "schemaVersion", "name", "enabled", "nested", "nullable", "entries");
        assertEquals(1, ResourceJson.requireInteger(object, "schemaVersion", "test object"));
        assertEquals("hkid", ResourceJson.requireString(object, "name", "test object"));
        assertTrue(ResourceJson.requireBoolean(object, "enabled", "test object"));
        assertTrue(ResourceJson.requireBoolean(
                ResourceJson.requireObject(object, "nested", "test object"), "ok", "nested"));
        assertNull(ResourceJson.requireNullableObject(object, "nullable", "test object"));
        assertNull(ResourceJson.requireNullableString(object, "nullable", "test object"));

        List<Object> entries = ResourceJson.requireArray(object, "entries", "test object");
        assertEquals(1, ResourceJson.requireInteger(
                ResourceJson.requireObjectElement(entries, 0, "entries[0]"), "id", "entries[0]"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireObjectElement(entries, 1, "entries[1]"));

        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireExactKeys(object, "test object", "schemaVersion"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireString(object, "schemaVersion", "test object"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireBoolean(object, "name", "test object"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireObject(object, "entries", "test object"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireArray(object, "nested", "test object"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireNullableObject(object, "name", "test object"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireNullableString(object, "schemaVersion", "test object"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireString(object, "nullable", "test object"));
    }

    @Test
    void validatesCanonicalIntegersAndRangeBoundaries() {
        Map<String, Object> valid = ResourceJson.parseObject(
                "{\"zero\":0,\"max\":2147483647,\"min\":-2147483648}");
        assertEquals(0, ResourceJson.requireInteger(valid, "zero", "test object"));
        assertEquals(Integer.MAX_VALUE, ResourceJson.requireInteger(valid, "max", "test object"));
        assertEquals(Integer.MIN_VALUE, ResourceJson.requireInteger(valid, "min", "test object"));
        valid.put("programmatic", 42);
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireInteger(valid, "programmatic", "test object"),
                "Expected requireInteger to reject non-parsed Java Integer values");

        Map<String, Object> invalid = ResourceJson.parseObject(
                "{\"negZero\":-0,\"fracZero\":1.0,\"frac\":1.5,\"exp\":1e2,\"expZero\":1E0,"
                        + "\"overflow\":2147483648,\"underflow\":-2147483649,"
                        + "\"str\":\"1\",\"bool\":true,\"nil\":null}");
        for (String key : invalid.keySet()) {
            assertThrows(
                    IllegalStateException.class,
                    () -> ResourceJson.requireInteger(invalid, key, "test object"),
                    "Expected requireInteger to reject " + key);
        }
    }

    private static String nestedArrays(int depth) {
        StringBuilder builder = new StringBuilder(depth * 2);
        for (int i = 0; i < depth; i++) {
            builder.append('[');
        }
        for (int i = 0; i < depth; i++) {
            builder.append(']');
        }
        return builder.toString();
    }

    private static String nestedObjects(int depth) {
        StringBuilder builder = new StringBuilder(depth * 6);
        for (int i = 0; i < depth - 1; i++) {
            builder.append("{\"a\":");
        }
        builder.append("{}");
        for (int i = 0; i < depth - 1; i++) {
            builder.append('}');
        }
        return builder.toString();
    }
}
