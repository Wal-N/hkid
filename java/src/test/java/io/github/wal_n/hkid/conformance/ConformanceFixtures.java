package io.github.wal_n.hkid.conformance;

import io.github.wal_n.hkid.internal.ResourceJson;
import io.github.wal_n.hkid.name.ChineseCommercialCode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

final class ConformanceFixtures {
    private static final int SUPPORTED_SCHEMA_VERSION = 1;
    private static final String CONTEXT = "conformance fixture";

    private ConformanceFixtures() {
        throw new AssertionError("ConformanceFixtures cannot be instantiated");
    }

    static Stream<Map<String, Object>> cases(String resourceName, String collectionName) {
        Map<String, Object> root = ResourceJson.readObject("conformance/" + resourceName);
        if (!isSupportedSchemaVersion(root, resourceName)) {
            throw new IllegalStateException(
                    "Unsupported or missing schemaVersion in " + resourceName);
        }

        Object collection = root.get(collectionName);
        if (!(collection instanceof List<?>)) {
            throw new IllegalStateException(
                    "Missing fixture array " + collectionName + " in " + resourceName);
        }

        List<Object> entries = ResourceJson.requireArray(root, collectionName, resourceName);
        List<Map<String, Object>> objects = new ArrayList<>(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            objects.add(ResourceJson.requireObjectElement(
                    entries, i, "Fixture entries in " + collectionName));
        }
        return objects.stream();
    }

    private static boolean isSupportedSchemaVersion(Map<String, Object> root, String resourceName) {
        try {
            return ResourceJson.requireInteger(root, "schemaVersion", resourceName)
                    == SUPPORTED_SCHEMA_VERSION;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    static String string(Map<String, Object> object, String memberName) {
        return ResourceJson.requireString(object, memberName, CONTEXT);
    }

    static int integer(Map<String, Object> object, String memberName) {
        return ResourceJson.requireInteger(object, memberName, CONTEXT);
    }

    static boolean bool(Map<String, Object> object, String memberName) {
        return ResourceJson.requireBoolean(object, memberName, CONTEXT);
    }

    static Map<String, Object> object(Map<String, Object> object, String memberName) {
        return ResourceJson.requireObject(object, memberName, CONTEXT);
    }

    static List<Object> array(Map<String, Object> object, String memberName) {
        return ResourceJson.requireArray(object, memberName, CONTEXT);
    }

    static List<String> strings(Map<String, Object> object, String memberName) {
        if (!(object.get(memberName) instanceof List<?>)) {
            throw new IllegalStateException("Missing fixture array " + memberName);
        }
        List<Object> values = ResourceJson.requireArray(object, memberName, CONTEXT);

        List<String> result = new ArrayList<>(values.size());
        for (Object value : values) {
            if (!(value instanceof String)) {
                throw new IllegalStateException(
                        "Fixture array " + memberName + " must contain only strings");
            }
            result.add((String) value);
        }
        return result;
    }

    static List<ChineseCommercialCode> commercialCodes(
            Map<String, Object> object, String memberName) {
        if (!(object.get(memberName) instanceof List<?>)) {
            throw new IllegalStateException("Missing fixture array " + memberName);
        }
        List<Object> values = ResourceJson.requireArray(object, memberName, CONTEXT);

        List<ChineseCommercialCode> result = new ArrayList<>(values.size());
        for (Object value : values) {
            result.add(commercialCode(value));
        }
        return result;
    }

    static ChineseCommercialCode commercialCode(Object value) {
        if (!(value instanceof Map<?, ?>)) {
            throw new IllegalStateException("Commercial code fixture must be an object");
        }

        Map<String, Object> object = asObjectMap(value);
        if (!object.containsKey("code")) {
            throw new IllegalStateException("Missing commercial code fixture field code");
        }
        for (String field : object.keySet()) {
            if (!"code".equals(field) && !"extensionNumber".equals(field)) {
                throw new IllegalStateException("Unknown commercial code fixture field " + field);
            }
        }
        return new ChineseCommercialCode(
                commercialCodeString(object, "code"),
                commercialCodeString(object, "extensionNumber"));
    }

    private static String commercialCodeString(Map<String, Object> object, String memberName) {
        Object value = object.get(memberName);
        if (value == null) {
            return null;
        }
        if (!(value instanceof String)) {
            throw new IllegalStateException(
                    "Commercial code fixture field " + memberName + " must be a string or null");
        }
        return (String) value;
    }

    static String nullableString(Map<String, Object> object, String memberName) {
        Object value = object.get(memberName);
        if (value == null) {
            return null;
        }
        if (!(value instanceof String)) {
            throw new IllegalStateException(
                    "Field " + memberName + " must be a string or null in " + CONTEXT);
        }
        return (String) value;
    }

    static String requireNullableString(Map<String, Object> object, String memberName) {
        return ResourceJson.requireNullableString(object, memberName, CONTEXT);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObjectMap(Object value) {
        return (Map<String, Object>) value;
    }
}
