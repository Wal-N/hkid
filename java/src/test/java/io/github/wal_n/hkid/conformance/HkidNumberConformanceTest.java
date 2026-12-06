package io.github.wal_n.hkid.conformance;

import io.github.wal_n.hkid.internal.ResourceJson;
import io.github.wal_n.hkid.number.DefinedPrefix;
import io.github.wal_n.hkid.number.HkidNumber;
import io.github.wal_n.hkid.number.HkidNumberUtil;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HkidNumberConformanceTest {
    private static final String FIXTURE = "hkid-number.json";

    @TestFactory
    Stream<DynamicTest> parsesAndFormatsSharedCases() {
        return ConformanceFixtures.cases(FIXTURE, "parseCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertParsedNumber(testCase)));
    }

    @TestFactory
    Stream<DynamicTest> rejectsSharedInvalidCases() {
        return ConformanceFixtures.cases(FIXTURE, "invalidParseCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertInvalidNumber(testCase)));
    }

    @TestFactory
    Stream<DynamicTest> validatesSharedCheckDigitCases() {
        return ConformanceFixtures.cases(FIXTURE, "checkDigitValidationCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> {
                            String input = ConformanceFixtures.requireNullableString(testCase, "input");
                            String checkDigit = ConformanceFixtures.requireNullableString(testCase, "checkDigit");
                            boolean expectValid = ConformanceFixtures.bool(testCase, "expectValid");
                            assertAll(
                                    () -> assertEquals(expectValid,
                                            HkidNumberUtil.isValidCheckDigit(input, checkDigit)),
                                    () -> assertEquals(expectValid,
                                            HkidNumber.isValidCheckDigit(input, checkDigit)));
                        }));
    }

    @TestFactory
    Stream<DynamicTest> describesSharedNumberPrefixesInBothLanguages() {
        return ConformanceFixtures.cases(FIXTURE, "prefixDescriptionCases")
                .map(testCase -> {
                    ResourceJson.requireExactKeys(testCase, FIXTURE,
                            "id", "input", "expectEnglish", "expectTraditionalChinese");
                    String id = ResourceJson.requireString(testCase, "id", FIXTURE);
                    return DynamicTest.dynamicTest(id, () -> {
                        HkidNumber number = new HkidNumber(ResourceJson.requireString(testCase, "input", id));
                        assertAll(
                                () -> assertEquals(ResourceJson.requireString(testCase, "expectEnglish", id),
                                        number.getPrefixDescription()),
                                () -> assertEquals(ResourceJson.requireString(testCase, "expectTraditionalChinese", id),
                                        number.getPrefixTraditionalChineseDescription()));
                    });
                });
    }

    @TestFactory
    Stream<DynamicTest> resolvesSharedBirthRegistrationPrefixes() {
        return ConformanceFixtures.cases(FIXTURE, "birthRegistrationPrefixCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertEquals(
                                ConformanceFixtures.nullableString(testCase, "expectPrefix"),
                                DefinedPrefix.fromHongKongBirthRegistrationDate(
                                                LocalDate.parse(ConformanceFixtures.string(testCase, "date")))
                                        .map(Enum::name)
                                        .orElse(null))));
    }

    @TestFactory
    Stream<DynamicTest> resolvesSharedFirstIssuePrefixes() {
        return ConformanceFixtures.cases(FIXTURE, "firstIssuePrefixCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> {
                            List<String> actual = Arrays.stream(
                                            DefinedPrefix.fromFirstIssueMonth(
                                                    YearMonth.parse(ConformanceFixtures.string(testCase, "month"))))
                                    .map(Enum::name)
                                    .collect(Collectors.toList());
                            assertEquals(
                                    ConformanceFixtures.strings(testCase, "expectPrefixes"),
                                    actual);
                        }));
    }

    private static void assertParsedNumber(Map<String, Object> testCase) {
        String input = ConformanceFixtures.requireNullableString(testCase, "input");
        HkidNumber number = new HkidNumber(input);
        Map<String, Object> expected = ConformanceFixtures.object(testCase, "expect");

        assertAll(
                () -> assertTrue(HkidNumberUtil.isValid(input)),
                () -> assertEquals(ConformanceFixtures.string(expected, "prefix"), number.getPrefix()),
                () -> assertEquals(ConformanceFixtures.string(expected, "numerals"), number.getNumerals()),
                () -> assertEquals(ConformanceFixtures.string(expected, "checkDigit"), number.getCheckDigit()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "withoutCheckDigit"),
                        number.toString(HkidNumber.Format.WITHOUT_CHECK_DIGIT)),
                () -> assertEquals(ConformanceFixtures.string(expected, "complete"), number.toString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "withoutParentheses"),
                        number.toString(HkidNumber.Format.WITHOUT_PARENTHESES)),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "complete"),
                        number.toString(HkidNumber.Format.COMPLETE)),
                () -> assertEquals(ConformanceFixtures.string(expected, "masked"), number.toMaskedString()));
    }

    private static void assertInvalidNumber(Map<String, Object> testCase) {
        String input = ConformanceFixtures.requireNullableString(testCase, "input");
        String expectedError = ConformanceFixtures.string(testCase, "expectError");

        assertFalse(HkidNumberUtil.isValid(input));

        if ("INVALID_CHECK_DIGIT".equals(expectedError)) {
            assertThrows(HkidNumber.InvalidCheckDigitException.class,
                    () -> new HkidNumber(input));
            return;
        }
        if ("INVALID_FORMAT".equals(expectedError)) {
            assertThrows(HkidNumber.InvalidHkidNumberFormatException.class,
                    () -> new HkidNumber(input));
            return;
        }
        throw new AssertionError("Unsupported shared error code " + expectedError);
    }
}
