package io.github.wal_n.hkid.internal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Strict UTF-8 JSON resource reader and schema helper for bundled reference data.
 */
public final class ResourceJson {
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
    public static JsonObject readObject(String resourceName) {
        if (resourceName == null || resourceName.trim().isEmpty()) {
            throw new IllegalArgumentException("JSON resource name cannot be empty");
        }

        InputStream inputStream = ResourceJson.class.getClassLoader().getResourceAsStream(resourceName);
        if (inputStream == null) {
            throw new IllegalStateException("JSON resource not found: " + resourceName);
        }

        try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
            JsonReader jsonReader = new UniqueKeysJsonReader(reader);
            jsonReader.setStrictness(Strictness.STRICT);
            JsonElement root = JsonParser.parseReader(jsonReader);
            if (!root.isJsonObject()) {
                throw new IllegalStateException("JSON resource root must be an object: " + resourceName);
            }
            if (jsonReader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalStateException("Unexpected trailing data in JSON resource: " + resourceName);
            }
            return root.getAsJsonObject();
        } catch (IOException | JsonParseException e) {
            throw new IllegalStateException("Failed to load JSON resource: " + resourceName, e);
        }
    }

    /**
     * Requires an object to contain exactly the supplied keys.
     *
     * @param object object whose keys are validated
     * @param context human-readable location included in error messages
     * @param expectedKeys complete set of required key names
     * @throws IllegalArgumentException if {@code expectedKeys} contains duplicates
     * @throws IllegalStateException if a required key is missing or an extra key is present
     */
    public static void requireExactKeys(JsonObject object, String context, String... expectedKeys) {
        Set<String> expected = new HashSet<>(Arrays.asList(expectedKeys));
        if (expected.size() != expectedKeys.length) {
            throw new IllegalArgumentException("Expected JSON keys contain duplicates");
        }

        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (!expected.contains(entry.getKey())) {
                throw new IllegalStateException(
                        "Unexpected field " + entry.getKey() + " in " + context);
            }
        }
        for (String expectedKey : expectedKeys) {
            if (!object.has(expectedKey)) {
                throw new IllegalStateException(
                        "Missing field " + expectedKey + " in " + context);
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
    public static JsonObject requireObject(JsonObject parent, String name, String context) {
        JsonElement element = requireNonNull(parent, name, context);
        if (!element.isJsonObject()) {
            throw wrongType(name, context, "an object");
        }
        return element.getAsJsonObject();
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
    public static JsonObject requireNullableObject(JsonObject parent, String name, String context) {
        JsonElement element = requirePresent(parent, name, context);
        if (element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonObject()) {
            throw wrongType(name, context, "an object or null");
        }
        return element.getAsJsonObject();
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
    public static JsonArray requireArray(JsonObject parent, String name, String context) {
        JsonElement element = requireNonNull(parent, name, context);
        if (!element.isJsonArray()) {
            throw wrongType(name, context, "an array");
        }
        return element.getAsJsonArray();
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
    public static String requireString(JsonObject parent, String name, String context) {
        JsonElement element = requireNonNull(parent, name, context);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw wrongType(name, context, "a string");
        }
        return element.getAsString();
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
    public static String requireNullableString(JsonObject parent, String name, String context) {
        JsonElement element = requirePresent(parent, name, context);
        if (element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw wrongType(name, context, "a string or null");
        }
        return element.getAsString();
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
    public static int requireInteger(JsonObject parent, String name, String context) {
        JsonElement element = requireNonNull(parent, name, context);
        if (!element.isJsonPrimitive()) {
            throw wrongType(name, context, "an integer");
        }

        JsonPrimitive primitive = element.getAsJsonPrimitive();
        String value = primitive.getAsString();
        if (!primitive.isNumber() || !value.matches("0|-?[1-9]\\d*")) {
            throw wrongType(name, context, "an integer");
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException(
                    "Integer field " + name + " is out of range in " + context, e);
        }
    }

    private static JsonElement requireNonNull(JsonObject parent, String name, String context) {
        JsonElement element = requirePresent(parent, name, context);
        if (element.isJsonNull()) {
            throw wrongType(name, context, "a non-null value");
        }
        return element;
    }

    private static JsonElement requirePresent(JsonObject parent, String name, String context) {
        if (!parent.has(name)) {
            throw new IllegalStateException("Missing field " + name + " in " + context);
        }
        return parent.get(name);
    }

    private static IllegalStateException wrongType(String name, String context, String expectedType) {
        return new IllegalStateException(
                "Field " + name + " must be " + expectedType + " in " + context);
    }

    private static final class UniqueKeysJsonReader extends JsonReader {
        private final Deque<Set<String>> objectKeys = new ArrayDeque<>();

        private UniqueKeysJsonReader(Reader reader) {
            super(reader);
        }

        @Override
        public void beginObject() throws IOException {
            super.beginObject();
            objectKeys.addLast(new HashSet<>());
        }

        @Override
        public void endObject() throws IOException {
            super.endObject();
            objectKeys.removeLast();
        }

        @Override
        public String nextName() throws IOException {
            String name = super.nextName();
            if (!objectKeys.getLast().add(name)) {
                throw new JsonParseException("Duplicate JSON field " + name + " at " + getPath());
            }
            return name;
        }
    }
}
