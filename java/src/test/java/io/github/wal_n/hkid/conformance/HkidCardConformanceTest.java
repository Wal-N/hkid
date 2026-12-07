package io.github.wal_n.hkid.conformance;

import io.github.wal_n.hkid.card.HkidCard;
import io.github.wal_n.hkid.card.HkidCardUtil;
import io.github.wal_n.hkid.card.HkidSuspicion;
import io.github.wal_n.hkid.card.Sex;
import io.github.wal_n.hkid.internal.ResourceJson;
import io.github.wal_n.hkid.name.ChineseCommercialCode;
import io.github.wal_n.hkid.number.HkidNumber;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ResourceLock("java.util.Locale.default")
class HkidCardConformanceTest {
    private static final String FIXTURE = "hkid-card.json";

    @TestFactory
    Stream<DynamicTest> constructsAndFormatsSharedCardCases() {
        return ConformanceFixtures.cases(FIXTURE, "cardCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertCard(testCase)));
    }

    @TestFactory
    Stream<DynamicTest> calculatesSharedAgeCases() {
        return ConformanceFixtures.cases(FIXTURE, "ageCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertAge(testCase)));
    }

    @TestFactory
    Stream<DynamicTest> rejectsSharedInvalidCardCases() {
        return ConformanceFixtures.cases(FIXTURE, "invalidCardCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertThrows(
                                IllegalArgumentException.class,
                                () -> buildCard(testCase))));
    }

    @TestFactory
    Stream<DynamicTest> validatesSharedAsOfCases() {
        return ConformanceFixtures.cases(FIXTURE, "asOfValidationCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertAsOfValidation(testCase)));
    }

    @TestFactory
    Stream<DynamicTest> findsSharedSuspicionCases() {
        return ConformanceFixtures.cases(FIXTURE, "suspicionCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertSuspicions(testCase)));
    }

    @TestFactory
    Stream<DynamicTest> describesSharedHolderCases() {
        return ConformanceFixtures.cases(FIXTURE, "holderDescriptionCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertHolderDescription(testCase)));
    }

    private static void assertCard(Map<String, Object> testCase) {
        HkidCard card = buildCard(ConformanceFixtures.object(testCase, "input"));
        Map<String, Object> expected = ConformanceFixtures.object(testCase, "expect");
        String hkidComplete = ConformanceFixtures.string(expected, "hkidComplete");
        LocalDate referenceDate = LocalDate.parse(
                ConformanceFixtures.string(testCase, "referenceDate"));

        assertAll(
                () -> assertEquals(hkidComplete, card.getHkidNumber().toString()),
                () -> assertEquals(hkidComplete, card.getHkidNumberString()),
                () -> assertEquals(hkidComplete, card.getHkidNumberString(null)),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "hkidWithoutCheckDigit"),
                        card.getHkidNumberString(HkidNumber.Format.WITHOUT_CHECK_DIGIT)),
                () -> assertEquals(
                        hkidComplete,
                        card.getHkidNumberString(HkidNumber.Format.COMPLETE)),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "hkidMasked"),
                        card.getMaskedHkidNumberString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "chineseName"),
                        card.getChineseNameString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "englishName"),
                        card.getEnglishNameString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "sexPrintedValue"),
                        card.getSexString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "dateOfBirth"),
                        card.getDateOfBirthString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "symbols"),
                        card.getSymbolsString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "firstRegistrationYearMonth"),
                        card.getFirstRegistrationYearMonthString()),
                () -> assertEquals(
                        ConformanceFixtures.string(expected, "dateOfRegistration"),
                        card.getDateOfRegistrationString()),
                () -> assertEquals(
                        Integer.valueOf(ConformanceFixtures.integer(expected, "age")),
                        card.getAge(referenceDate).orElse(null)),
                () -> assertDoesNotThrow(() -> card.validateAsOf(referenceDate)));

        if (expected.containsKey("chineseCommercialCodes")) {
            List<Object> expectedCodes = ConformanceFixtures.array(expected, "chineseCommercialCodes");
            assertCommercialCodes(expectedCodes, card.getChineseCommercialCodes());
            assertCommercialCodes(expectedCodes, card.getChineseName().getCommercialCodes());
        }
    }

    private static void assertCommercialCodes(
            List<Object> expected, List<ChineseCommercialCode> actual) {
        assertEquals(expected.size(), actual.size());
        for (int index = 0; index < expected.size(); index++) {
            Map<String, Object> expectedCode = ResourceJson.requireObjectElement(
                    expected, index, "chineseCommercialCodes[" + index + "]");
            ChineseCommercialCode actualCode = actual.get(index);
            assertAll("Commercial code " + index,
                    () -> assertEquals(ConformanceFixtures.string(expectedCode, "code"),
                            actualCode.getCode()),
                    () -> assertEquals(
                            ConformanceFixtures.nullableString(expectedCode, "extensionNumber"),
                            actualCode.getExtensionNumber().orElse(null)),
                    () -> assertEquals(ConformanceFixtures.string(expectedCode, "display"),
                            actualCode.toString()));
        }
    }

    private static void assertAge(Map<String, Object> testCase) {
        HkidCard card = HkidCard.builder()
                .dateOfBirth(LocalDate.parse(
                        ConformanceFixtures.string(testCase, "dateOfBirth")))
                .build();
        LocalDate referenceDate = LocalDate.parse(
                ConformanceFixtures.string(testCase, "referenceDate"));

        assertEquals(
                Integer.valueOf(ConformanceFixtures.integer(testCase, "expectAge")),
                card.getAge(referenceDate).orElse(null));
    }

    private static void assertAsOfValidation(Map<String, Object> testCase) {
        HkidCard card = buildCard(testCase);
        LocalDate referenceDate = LocalDate.parse(
                ConformanceFixtures.string(testCase, "referenceDate"));

        if (ConformanceFixtures.bool(testCase, "expectValid")) {
            assertDoesNotThrow(() -> card.validateAsOf(referenceDate));
        } else {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> card.validateAsOf(referenceDate));
        }
    }

    private static void assertSuspicions(Map<String, Object> testCase) {
        HkidCard card = buildCard(ConformanceFixtures.object(testCase, "input"));
        List<String> expected = ConformanceFixtures.strings(testCase, "expectReasons");
        assertAll(
                () -> assertEquals(expected, card.findSuspicions().stream()
                        .map(HkidSuspicion::name).collect(Collectors.toList())),
                () -> assertEquals(expected, HkidCardUtil.findSuspicions(card).stream()
                        .map(HkidSuspicion::name).collect(Collectors.toList())),
                () -> assertEquals(!expected.isEmpty(), card.isSuspicious()),
                () -> assertEquals(!expected.isEmpty(), HkidCardUtil.isSuspicious(card)));
    }

    private static void assertHolderDescription(Map<String, Object> testCase) {
        HkidCard card = buildCard(ConformanceFixtures.object(testCase, "input"));
        LocalDate referenceDate = LocalDate.parse(ConformanceFixtures.string(testCase, "referenceDate"));
        String languageTag = ConformanceFixtures.nullableString(testCase, "locale");
        String defaultLanguageTag = ConformanceFixtures.nullableString(testCase, "defaultLocale");
        if (languageTag == null && defaultLanguageTag == null) {
            throw new IllegalStateException("Holder description needs locale or defaultLocale");
        }
        Locale locale = languageTag == null ? null : Locale.forLanguageTag(languageTag);
        String expected = ConformanceFixtures.string(testCase, "expectDescription");
        Locale original = Locale.getDefault();
        Locale originalDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale originalFormat = Locale.getDefault(Locale.Category.FORMAT);
        try {
            if (defaultLanguageTag != null) {
                Locale.setDefault(Locale.forLanguageTag(defaultLanguageTag));
            }
            assertAll(
                    () -> assertEquals(expected, card.describeHolder(locale, referenceDate)),
                    () -> assertEquals(expected,
                            HkidCardUtil.describeHolder(card, locale, referenceDate)));
        } finally {
            Locale.setDefault(original);
            Locale.setDefault(Locale.Category.DISPLAY, originalDisplay);
            Locale.setDefault(Locale.Category.FORMAT, originalFormat);
        }
    }

    private static HkidCard buildCard(Map<String, Object> input) {
        HkidCard.Builder builder = HkidCard.builder();
        String hkidNumber = ConformanceFixtures.nullableString(input, "hkidNumber");
        if (hkidNumber != null) {
            builder.hkidNumber(new HkidNumber(hkidNumber));
        }
        builder.chineseSurname(ConformanceFixtures.nullableString(input, "chineseSurname"))
                .chinesePersonalName(ConformanceFixtures.nullableString(input, "chinesePersonalName"))
                .englishSurname(ConformanceFixtures.nullableString(input, "englishSurname"))
                .englishPersonalName(ConformanceFixtures.nullableString(input, "englishPersonalName"));
        if (input.get("chineseCommercialCodes") != null) {
            builder.chineseCommercialCodes(
                    ConformanceFixtures.commercialCodes(input, "chineseCommercialCodes"));
        }
        String sex = ConformanceFixtures.nullableString(input, "sex");
        if (sex != null) {
            builder.sex(Sex.fromEnglishMarker(sex));
        }
        String symbols = ConformanceFixtures.nullableString(input, "symbols");
        if (symbols != null) {
            builder.symbolCodes(symbols);
        }

        String dateOfBirth = ConformanceFixtures.nullableString(input, "dateOfBirth");
        if (dateOfBirth != null) {
            builder.dateOfBirth(LocalDate.parse(dateOfBirth));
        }

        String firstRegistrationYearMonth =
                ConformanceFixtures.nullableString(input, "firstRegistrationYearMonth");
        if (firstRegistrationYearMonth != null) {
            builder.firstRegistrationYearMonth(
                    YearMonth.parse(firstRegistrationYearMonth));
        }

        String dateOfRegistration =
                ConformanceFixtures.nullableString(input, "dateOfRegistration");
        if (dateOfRegistration != null) {
            builder.dateOfRegistration(LocalDate.parse(dateOfRegistration));
        }
        return builder.build();
    }
}
