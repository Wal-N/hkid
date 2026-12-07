package io.github.wal_n.hkid.card;

import io.github.wal_n.hkid.internal.ResourceJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CardGenerationDefaultsTest {
    private static final String RESOURCE = "io/github/wal_n/hkid/data/card-generation.json";
    private final Map<String, Object> config = loadDefaultConfig();

    @Test
    void loadsCustomAgeRangeAndSingleNonZeroBirthplace() {
        Map<String, Object> ages = section(config, "defaultAgeRange");
        ages.put("min", number(90));
        ages.put("max", number(90));
        Map<String, Object> weights = section(config, "birthplaceWeights");
        weights.put("BORN_IN_HONG_KONG", number(0));
        weights.put("BORN_IN_MAINLAND", number(0));
        weights.put("BORN_IN_MACAO", number(1));
        weights.put("BORN_ELSEWHERE", number(0));

        HkidCardUtil.CardGenerationDefaults loaded = HkidCardUtil.CardGenerationDefaults.load(config);

        assertEquals(90, loaded.minAge);
        assertEquals(90, loaded.maxAge);
        assertEquals(1, loaded.totalWeight());
        assertEquals(HkidSymbol.BORN_IN_MACAO, loaded.birthplaceForTicket(0));
        assertThrows(IllegalArgumentException.class, () -> loaded.birthplaceForTicket(1));
    }

    @Test
    void acceptsAgeAndWeightSumUpperBoundaries() {
        Map<String, Object> ages = section(config, "defaultAgeRange");
        ages.put("min", number(11));
        ages.put("max", number(100));
        Map<String, Object> weights = section(config, "birthplaceWeights");
        weights.put("BORN_IN_HONG_KONG", number(Integer.MAX_VALUE - 1));
        weights.put("BORN_IN_MAINLAND", number(0));
        weights.put("BORN_IN_MACAO", number(0));
        weights.put("BORN_ELSEWHERE", number(1));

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
        config.put("schemaVersion", ResourceJson.parse(jsonValue));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(config));
    }

    @Test
    void rejectsMissingExtraAndNonObjectSections() {
        Map<String, Object> extraRoot = loadDefaultConfig();
        extraRoot.put("extra", true);
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(extraRoot));

        Map<String, Object> missingAges = loadDefaultConfig();
        missingAges.remove("defaultAgeRange");
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(missingAges));

        Map<String, Object> arrayAges = loadDefaultConfig();
        arrayAges.put("defaultAgeRange", ResourceJson.parse("[11, 85]"));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(arrayAges));

        Map<String, Object> extraAgeKey = loadDefaultConfig();
        section(extraAgeKey, "defaultAgeRange").put("step", number(1));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(extraAgeKey));

        Map<String, Object> arrayWeights = loadDefaultConfig();
        arrayWeights.put("birthplaceWeights", ResourceJson.parse("[1, 1, 1, 1]"));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(arrayWeights));

        Map<String, Object> missingWeight = loadDefaultConfig();
        section(missingWeight, "birthplaceWeights").remove("BORN_ELSEWHERE");
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(missingWeight));

        Map<String, Object> extraWeight = loadDefaultConfig();
        section(extraWeight, "birthplaceWeights").put("RIGHT_OF_ABODE", number(1));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(extraWeight));
    }

    @ParameterizedTest
    @CsvSource({
            "10, 85",
            "11, 101",
            "50, 40"
    })
    void rejectsInvalidAgeRanges(int min, int max) {
        Map<String, Object> ages = section(config, "defaultAgeRange");
        ages.put("min", number(min));
        ages.put("max", number(max));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(config));
    }

    @Test
    void rejectsNegativeZeroSumAndOverflowingBirthplaceWeights() {
        Map<String, Object> negative = loadDefaultConfig();
        section(negative, "birthplaceWeights").put("BORN_IN_MACAO", number(-1));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(negative));

        Map<String, Object> allZero = loadDefaultConfig();
        Map<String, Object> zeroWeights = section(allZero, "birthplaceWeights");
        zeroWeights.put("BORN_IN_HONG_KONG", number(0));
        zeroWeights.put("BORN_IN_MAINLAND", number(0));
        zeroWeights.put("BORN_IN_MACAO", number(0));
        zeroWeights.put("BORN_ELSEWHERE", number(0));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(allZero));

        Map<String, Object> overflow = loadDefaultConfig();
        Map<String, Object> overflowWeights = section(overflow, "birthplaceWeights");
        overflowWeights.put("BORN_IN_HONG_KONG", number(Integer.MAX_VALUE));
        overflowWeights.put("BORN_IN_MAINLAND", number(1));
        overflowWeights.put("BORN_IN_MACAO", number(0));
        overflowWeights.put("BORN_ELSEWHERE", number(0));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(overflow));

        Map<String, Object> negativeZero = loadDefaultConfig();
        section(negativeZero, "birthplaceWeights")
                .put("BORN_IN_HONG_KONG", ResourceJson.parse("-0"));
        assertThrows(IllegalStateException.class, () -> HkidCardUtil.CardGenerationDefaults.load(negativeZero));
    }

    private static Object number(int value) {
        return ResourceJson.parse(Integer.toString(value));
    }

    private static Map<String, Object> loadDefaultConfig() {
        return ResourceJson.readObject(RESOURCE);
    }

    private static Map<String, Object> section(Map<String, Object> root, String name) {
        return ResourceJson.requireObject(root, name, RESOURCE);
    }
}
