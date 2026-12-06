package io.github.wal_n.hkid.number;

import io.github.wal_n.hkid.internal.ResourceJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefinedPrefixDataTest {
    private final Map<String, Object> table =
            ResourceJson.readObject("io/github/wal_n/hkid/data/defined-prefixes.json");
    private final List<Object> prefixes =
            ResourceJson.requireArray(table, "prefixes", "defined-prefixes.json");
    private final Map<String, Object> entry =
            ResourceJson.requireObjectElement(prefixes, 0, "prefixes[0]");

    @Test
    void acceptsLegacyEntriesWithoutBirthDateCutoffsAndRejectsUnknownFields() {
        for (int i = 0; i < prefixes.size(); i++) {
            ResourceJson.requireObjectElement(prefixes, i, "prefixes[" + i + "]")
                    .remove("birthDateEndExclusive");
        }
        assertDoesNotThrow(() -> DefinedPrefix.loadMetadata(table));

        entry.put("birthDateEnd", "1983-03-28");
        assertThrows(IllegalStateException.class, () -> DefinedPrefix.loadMetadata(table));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "1963", "true", "{}", "\"1983-02-30\""})
    void requiresAnExplicitCutoffToBeAnIsoDateString(String jsonValue) {
        entry.put("birthDateEndExclusive", ResourceJson.parse(jsonValue));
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
        Map<String, Object> period = new LinkedHashMap<>();
        period.put("basis", "FIRST_ISSUE");
        period.put("start", "1949-01-01");
        period.put("endExclusive", end);
        entry.put("period", period);
        entry.put("birthDateEndExclusive", cutoff);

        if (valid) {
            assertDoesNotThrow(() -> DefinedPrefix.loadMetadata(table));
        } else {
            assertThrows(IllegalStateException.class, () -> DefinedPrefix.loadMetadata(table));
        }
    }

    @Test
    void acceptsAnExplicitCutoffWithoutAnAllocationPeriod() {
        entry.put("period", null);
        entry.put("birthDateEndExclusive", "2009-01-02");
        assertDoesNotThrow(() -> DefinedPrefix.loadMetadata(table));
    }
}
