package io.github.wal_n.hkid.card;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.wal_n.hkid.internal.ResourceJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CardGenerationDefaultsTest {
    private final JsonObject config =
            ResourceJson.readObject("io/github/wal_n/hkid/data/card-generation.json");

    @Test
    void loadsCustomAgeRangeAndSingleNonZeroBirthplace() {
        JsonObject ages = config.getAsJsonObject("defaultAgeRange");
        ages.addProperty("min", 90);
        ages.addProperty("max", 90);
        JsonObject weights = config.getAsJsonObject("birthplaceWeights");
        weights.addProperty("BORN_IN_HONG_KONG", 0);
        weights.addProperty("BORN_IN_MAINLAND", 0);
        weights.addProperty("BORN_IN_MACAO", 1);
        weights.addProperty("BORN_ELSEWHERE", 0);

        HkidCardUtil.CardGenerationDefaults loaded = HkidCardUtil.CardGenerationDefaults.load(config);

        assertEquals(90, loaded.minAge);
        assertEquals(90, loaded.maxAge);
        assertEquals(1, loaded.totalWeight());
        assertEquals(HkidSymbol.BORN_IN_MACAO, loaded.birthplaceForTicket(0));
        assertThrows(IllegalArgumentException.class, () -> loaded.birthplaceForTicket(1));
    }

    @Test
    void acceptsAgeAndWeightSumUpperBoundaries() {
        JsonObject ages = config.getAsJsonObject("defaultAgeRange");
        ages.addProperty("min", 11);
        ages.addProperty("max", 100);
        JsonObject weights = config.getAsJsonObject("birthplaceWeights");
        weights.addProperty("BORN_IN_HONG_KONG", Integer.MAX_VALUE - 1);
        weights.addProperty("BORN_IN_MAINLAND", 0);
        weights.addProperty("BORN_IN_MACAO", 0);
        weights.addProperty("BORN_ELSEWHERE", 1);

        HkidCardUtil.CardGenerationDefaults loaded = HkidCardUtil.CardGenerationDefaults.load(config);

        assertEquals(11, loaded.minAge);
        assertEquals(100, loaded.maxAge);
        assertEquals(Integer.MAX_VALUE, loaded.totalWeight());
        assertEquals(HkidSymbol.BORN_IN_HONG_KONG, loaded.birthplaceForTicket(Integer.MAX_VALUE - 2));
        assertEquals(HkidSymbol.BORN_ELSEWHERE, loaded.birthplaceForTicket(Integer.MAX_VALUE - 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "2", "1.5", "\"1\"", "null"})
    void rejectsUnsupportedSchemaVersions(String jsonValue) {
        config.add("schemaVersion", JsonParser.parseString(jsonValue));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(config));
    }

    @Test
    void rejectsMissingExtraAndNonObjectSections() {
        JsonObject extraRoot = config.deepCopy();
        extraRoot.addProperty("extra", true);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(extraRoot));

        JsonObject missingAges = config.deepCopy();
        missingAges.remove("defaultAgeRange");
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(missingAges));

        JsonObject arrayAges = config.deepCopy();
        arrayAges.add("defaultAgeRange", JsonParser.parseString("[11, 85]"));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(arrayAges));

        JsonObject extraAgeKey = config.deepCopy();
        extraAgeKey.getAsJsonObject("defaultAgeRange").addProperty("step", 1);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(extraAgeKey));

        JsonObject arrayWeights = config.deepCopy();
        arrayWeights.add("birthplaceWeights", JsonParser.parseString("[1, 1, 1, 1]"));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(arrayWeights));

        JsonObject missingWeight = config.deepCopy();
        missingWeight.getAsJsonObject("birthplaceWeights").remove("BORN_ELSEWHERE");
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(missingWeight));

        JsonObject extraWeight = config.deepCopy();
        extraWeight.getAsJsonObject("birthplaceWeights").addProperty("RIGHT_OF_ABODE", 1);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(extraWeight));
    }

    @ParameterizedTest
    @CsvSource({
            "10, 85",
            "11, 101",
            "50, 40"
    })
    void rejectsInvalidAgeRanges(int min, int max) {
        JsonObject ages = config.getAsJsonObject("defaultAgeRange");
        ages.addProperty("min", min);
        ages.addProperty("max", max);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(config));
    }

    @Test
    void rejectsNegativeZeroSumAndOverflowingBirthplaceWeights() {
        JsonObject negative = config.deepCopy();
        negative.getAsJsonObject("birthplaceWeights").addProperty("BORN_IN_MACAO", -1);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(negative));

        JsonObject allZero = config.deepCopy();
        JsonObject zeroWeights = allZero.getAsJsonObject("birthplaceWeights");
        zeroWeights.addProperty("BORN_IN_HONG_KONG", 0);
        zeroWeights.addProperty("BORN_IN_MAINLAND", 0);
        zeroWeights.addProperty("BORN_IN_MACAO", 0);
        zeroWeights.addProperty("BORN_ELSEWHERE", 0);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(allZero));

        JsonObject overflow = config.deepCopy();
        JsonObject overflowWeights = overflow.getAsJsonObject("birthplaceWeights");
        overflowWeights.addProperty("BORN_IN_HONG_KONG", Integer.MAX_VALUE);
        overflowWeights.addProperty("BORN_IN_MAINLAND", 1);
        overflowWeights.addProperty("BORN_IN_MACAO", 0);
        overflowWeights.addProperty("BORN_ELSEWHERE", 0);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(overflow));

        JsonObject negativeZero = config.deepCopy();
        negativeZero.getAsJsonObject("birthplaceWeights")
                .add("BORN_IN_HONG_KONG", JsonParser.parseString("-0"));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(negativeZero));
    }
}
