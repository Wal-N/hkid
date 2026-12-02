package io.github.wal_n.hkid.number;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.wal_n.hkid.internal.ResourceJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefinedPrefixDataTest {
    private final JsonObject table = ResourceJson.readObject("io/github/wal_n/hkid/data/defined-prefixes.json");
    private final JsonObject entry = table.getAsJsonArray("prefixes").get(0).getAsJsonObject();

    @Test
    void acceptsLegacyEntriesWithoutBirthDateCutoffsAndRejectsUnknownFields() {
        table.getAsJsonArray("prefixes").forEach(row -> row.getAsJsonObject().remove("birthDateEndExclusive"));
        assertDoesNotThrow(() -> DefinedPrefix.loadMetadata(table));

        entry.addProperty("birthDateEnd", "1983-03-28");
        assertThrows(IllegalStateException.class, () -> DefinedPrefix.loadMetadata(table));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "1963", "true", "{}", "\"1983-02-30\""})
    void requiresAnExplicitCutoffToBeAnIsoDateString(String jsonValue) {
        entry.add("birthDateEndExclusive", JsonParser.parseString(jsonValue));
        assertThrows(IllegalStateException.class, () -> DefinedPrefix.loadMetadata(table));
    }

    @ParameterizedTest
    @CsvSource({
            "1963-01-01, 1962-12-31, false",
            "1963-01-01, 1963-01-01, true",
            "1963-01-01, 1983-03-28, true",
            ", 1983-03-28, false"
    })
    void explicitCutoffMustCoverEveryDayOfASuppliedPeriod(String end, String cutoff, boolean valid) {
        JsonObject period = new JsonObject();
        period.addProperty("basis", "FIRST_ISSUE");
        period.addProperty("start", "1949-01-01");
        period.addProperty("endExclusive", end);
        entry.add("period", period);
        entry.addProperty("birthDateEndExclusive", cutoff);

        if (valid) {
            assertDoesNotThrow(() -> DefinedPrefix.loadMetadata(table));
        } else {
            assertThrows(IllegalStateException.class, () -> DefinedPrefix.loadMetadata(table));
        }
    }

    @Test
    void acceptsAnExplicitCutoffWithoutAnAllocationPeriod() {
        entry.add("period", JsonNull.INSTANCE);
        entry.addProperty("birthDateEndExclusive", "2009-01-02");
        assertDoesNotThrow(() -> DefinedPrefix.loadMetadata(table));
    }
}
