package io.github.wal_n.hkid.conformance;

import io.github.wal_n.hkid.internal.ResourceJson;
import io.github.wal_n.hkid.name.ChineseCommercialCode;
import io.github.wal_n.hkid.name.ChineseName;
import io.github.wal_n.hkid.name.EnglishName;
import io.github.wal_n.hkid.name.EnglishNameUtil;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HkidNamesConformanceTest {
    private static final String FIXTURE = "hkid-names.json";

    @TestFactory
    Stream<DynamicTest> constructsSharedChineseNameCases() {
        return ConformanceFixtures.cases(FIXTURE, "chineseNameCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> {
                            ChineseName name = buildChineseName(testCase);
                            assertAll(
                                    () -> assertEquals(
                                            ConformanceFixtures.string(testCase, "expectFullName"),
                                            name.getFullNameString()),
                                    () -> assertEquals(
                                            ConformanceFixtures.string(testCase, "surname"),
                                            name.getSurname()),
                                    () -> assertEquals(
                                            ConformanceFixtures.string(testCase, "personalName"),
                                            name.getPersonalName()),
                                    () -> assertCommercialCodes(testCase, name.getCommercialCodes()));
                        }));
    }

    @TestFactory
    Stream<DynamicTest> rejectsSharedInvalidChineseNameCases() {
        return ConformanceFixtures.cases(FIXTURE, "invalidChineseNameCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertThrows(
                                IllegalArgumentException.class,
                                () -> buildChineseName(testCase))));
    }

    @TestFactory
    Stream<DynamicTest> validatesSharedEnglishNameCases() {
        return ConformanceFixtures.cases(FIXTURE, "englishNameValidationCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertEquals(
                                ConformanceFixtures.bool(testCase, "expectValid"),
                                EnglishNameUtil.isValid(
                                        ConformanceFixtures.nullableString(testCase, "surname"),
                                        ConformanceFixtures.nullableString(testCase, "personalName")))));
    }

    @TestFactory
    Stream<DynamicTest> constructsSharedEnglishNameCases() {
        return ConformanceFixtures.cases(FIXTURE, "englishNameCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> {
                            EnglishName name = buildEnglishName(testCase);
                            assertAll(
                                    () -> assertEquals(
                                            ConformanceFixtures.string(testCase, "expectFullName"),
                                            name.getFullNameString()),
                                    () -> assertEquals(
                                            expectedNamePart(testCase, "surname", "expectSurname"),
                                            name.getSurname()),
                                    () -> assertEquals(
                                            expectedNamePart(testCase, "personalName", "expectPersonalName"),
                                            name.getPersonalName()));
                        }));
    }

    @TestFactory
    Stream<DynamicTest> rejectsSharedInvalidEnglishNameCases() {
        return ConformanceFixtures.cases(FIXTURE, "invalidEnglishNameCases")
                .map(testCase -> DynamicTest.dynamicTest(
                        ConformanceFixtures.string(testCase, "id"),
                        () -> assertThrows(
                                IllegalArgumentException.class,
                                () -> buildEnglishName(testCase))));
    }

    private static void assertCommercialCodes(
            Map<String, Object> testCase, List<ChineseCommercialCode> actual) {
        List<Object> expected = ConformanceFixtures.array(
                testCase,
                testCase.containsKey("expectCommercialCodes") ? "expectCommercialCodes" : "commercialCodes");
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            Map<String, Object> value = ResourceJson.requireObjectElement(expected, i, "commercialCodes[" + i + "]");
            String code = ConformanceFixtures.string(value, "code");
            String extension = ConformanceFixtures.nullableString(value, "extensionNumber");
            String display = value.containsKey("display") ? ConformanceFixtures.string(value, "display") : code;
            ChineseCommercialCode actualCode = actual.get(i);
            assertAll(
                    () -> assertEquals(code, actualCode.getCode()),
                    () -> assertEquals(extension, actualCode.getExtensionNumber().orElse(null)),
                    () -> assertEquals(display, actualCode.toString()));
        }
    }

    private static ChineseName buildChineseName(Map<String, Object> testCase) {
        return new ChineseName(
                ConformanceFixtures.string(testCase, "surname"),
                ConformanceFixtures.string(testCase, "personalName"),
                ConformanceFixtures.commercialCodes(testCase, "commercialCodes"));
    }

    private static EnglishName buildEnglishName(Map<String, Object> testCase) {
        return new EnglishName(
                ConformanceFixtures.requireNullableString(testCase, "surname"),
                ConformanceFixtures.requireNullableString(testCase, "personalName"));
    }

    private static String expectedNamePart(
            Map<String, Object> testCase, String inputField, String expectedField) {
        return ConformanceFixtures.string(
                testCase, testCase.containsKey(expectedField) ? expectedField : inputField);
    }
}
