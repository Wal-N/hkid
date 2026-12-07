package io.github.wal_n.hkid.conformance;

import io.github.wal_n.hkid.card.HkidSymbols;
import io.github.wal_n.hkid.card.HkidSymbolsUtil;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HkidSymbolsConformanceTest {
    private static final String FIXTURE = "hkid-symbols.json";

    @TestFactory
    Stream<DynamicTest> parsesAndCanonicalizesSharedCases() {
        return ConformanceFixtures.cases(FIXTURE, "parseCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> {
                            String input = ConformanceFixtures.requireNullableString(testCase, "input");
                            assertAll(
                                    () -> assertEquals(ConformanceFixtures.string(testCase, "expectCanonical"),
                                            HkidSymbols.parse(input).toString()),
                                    () -> assertTrue(HkidSymbolsUtil.isValid(input)));
                        }));
    }

    @TestFactory
    Stream<DynamicTest> rejectsSharedInvalidCases() {
        return ConformanceFixtures.cases(FIXTURE, "invalidParseCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> {
                            String input = ConformanceFixtures.requireNullableString(testCase, "input");
                            assertAll(
                                    () -> assertThrows(IllegalArgumentException.class,
                                            () -> HkidSymbols.parse(input)),
                                    () -> assertFalse(HkidSymbolsUtil.isValid(input)));
                        }));
    }

    @TestFactory
    Stream<DynamicTest> validatesSharedAgeCases() {
        return ConformanceFixtures.cases(FIXTURE, "ageValidationCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertAgeValidation(testCase)));
    }

    private static void assertAgeValidation(Map<String, Object> testCase) {
        HkidSymbols symbols = HkidSymbols.parse(ConformanceFixtures.string(testCase, "symbols"));
        LocalDate dateOfBirth = LocalDate.parse(ConformanceFixtures.string(testCase, "dateOfBirth"));
        LocalDate referenceDate = LocalDate.parse(ConformanceFixtures.string(testCase, "referenceDate"));

        if (ConformanceFixtures.bool(testCase, "expectValid")) {
            assertDoesNotThrow(() -> symbols.validateAge(dateOfBirth, referenceDate));
        } else {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> symbols.validateAge(dateOfBirth, referenceDate));
        }
    }
}
