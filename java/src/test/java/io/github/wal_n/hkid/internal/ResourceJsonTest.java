package io.github.wal_n.hkid.internal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResourceJsonTest {
    @ParameterizedTest
    @ValueSource(strings = {"invalid-trailing-comma.json", "invalid-trailing-content.json", "invalid-duplicate-key.json"})
    void rejectsInvalidJsonResources(String resource) {
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.readObject(
                        "io/github/wal_n/hkid/internal/" + resource));
    }

    @Test
    void validatesKeysAndTypesWithoutCoercion() {
        JsonObject object = JsonParser.parseString(
                "{\"schemaVersion\":1,\"entries\":[]}").getAsJsonObject();

        ResourceJson.requireExactKeys(object, "test object", "schemaVersion", "entries");
        assertEquals(1, ResourceJson.requireInteger(object, "schemaVersion", "test object"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireExactKeys(object, "test object", "schemaVersion"));
        assertThrows(
                IllegalStateException.class,
                () -> ResourceJson.requireString(object, "schemaVersion", "test object"));
    }

    @Test
    void rejectsNegativeZeroAsAnInteger() {
        JsonObject object = JsonParser.parseString("{\"positive\":0,\"negative\":-0}").getAsJsonObject();

        assertEquals(0, ResourceJson.requireInteger(object, "positive", "test object"));
        assertThrows(IllegalStateException.class,
                () -> ResourceJson.requireInteger(object, "negative", "test object"));
    }
}
