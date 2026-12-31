import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PatientMatcherTest {

    static final LocalDate DOB = LocalDate.of(1990, 4, 12);
    static final String PHONE = "+61 491 570 006";
    static final String EMAIL = "jane@example.com";

    static final LocalDate OTHER_DOB = LocalDate.of(1960, 1, 1);
    static final String OTHER_PHONE = "+61 491 570 156";
    static final String OTHER_EMAIL = "bob@example.com";

    static final PatientMatcher.Patient JANE = jane("P1", null);

    // --- Matching fields ---

    // 1 = same as Jane; all 16 combinations
    @ParameterizedTest
    @CsvSource({
            // name, dob, phone, email, expected
            "0, 0, 0, 0, NO_MATCH",
            "1, 0, 0, 0, NO_MATCH",
            "0, 1, 0, 0, NO_MATCH",
            "0, 0, 1, 0, NO_MATCH",
            "0, 0, 0, 1, NO_MATCH",
            "1, 1, 0, 0, REVIEW",
            "1, 0, 1, 0, REVIEW",
            "1, 0, 0, 1, REVIEW",
            "0, 1, 1, 0, REVIEW",
            "0, 1, 0, 1, REVIEW",
            "0, 0, 1, 1, REVIEW",
            "0, 1, 1, 1, REVIEW",
            "1, 0, 1, 1, REVIEW",
            "1, 1, 1, 0, AUTO_MATCH",
            "1, 1, 0, 1, AUTO_MATCH",
            "1, 1, 1, 1, AUTO_MATCH"
    })
    void fieldCombinations(int name, int dob, int phone, int email, String expected) {
        var incoming = patient(
                null,
                name == 1 ? "Jane Doe" : "Bob Ray",
                dob == 1 ? DOB : OTHER_DOB,
                phone == 1 ? PHONE : OTHER_PHONE,
                email == 1 ? EMAIL : OTHER_EMAIL,
                null);

        assertDecision(expected, incoming, JANE);
    }

    @Test
    void noExistingPatients() {
        assertDecision("NO_MATCH", jane(null, null));
    }

    @Test
    void missingValuesNeverMatch() {
        var incoming = patient(null, null, null, null, null, null);
        var existing = patient("P1", null, null, null, null, null);
        assertDecision("NO_MATCH", incoming, existing);

        var blankIncoming = patient(null, " ", null, " ", " ", " ");
        var blankExisting = patient("P1", "", null, "", "", "");
        assertDecision("NO_MATCH", blankIncoming, blankExisting);
    }

    @Test
    void missingEmailStillMatches() {
        var incoming = patient(null, "Jane Doe", DOB, PHONE, null, null);

        assertDecision("AUTO_MATCH", incoming, JANE);
    }

    @Test
    void anyPhoneMayMatch() {
        Set<String> phones = Set.of(OTHER_PHONE, PHONE);
        var incoming = new PatientMatcher.Patient(null, "Jane Doe", DOB, phones, null, null);

        assertDecision("AUTO_MATCH", incoming, JANE);
    }

    // --- Several records or people ---

    @Test
    void twoPeopleMatchingEquallyNeedReview() {
        assertDecision("REVIEW", jane(null, null), JANE, jane("P2", null));
    }

    @Test
    void twoRecordsOfOnePersonStillMatch() {
        assertDecision("AUTO_MATCH", jane(null, null), JANE, jane("P1", null));
    }

    @Test
    void twinDoesNotBlockMatch() {
        var twin = patient("P2", "Emma Doe", DOB, PHONE, EMAIL, null);

        assertDecision("AUTO_MATCH", jane(null, null), twin, JANE);
        assertDecision("REVIEW", jane(null, null), twin);
    }

    @Test
    void existingRecordNeedsPersonId() {
        var withoutPersonId = List.of(jane(null, null));

        assertThrows(NullPointerException.class, () -> PatientMatcher.match(JANE, withoutPersonId));
    }

    // --- IHI ---

    @Test
    void ihiConflictNeedsReview() {
        assertDecision("REVIEW", jane(null, "AB1"), jane("P1", "AB2"));
    }

    @Test
    void ihiFormattingIsNotAConflict() {
        assertDecision("AUTO_MATCH", jane(null, "ab-1"), jane("P1", "AB 1"));
    }

    @Test
    void ihiConflictOnAnyRecordOfPerson() {
        var incoming = jane(null, "AB1");
        var otherRecord = bob("P1", "AB2");

        assertDecision("REVIEW", incoming, JANE, otherRecord);
        assertDecision("REVIEW", incoming, otherRecord, JANE);
    }

    @Test
    void sameIhiAloneNeedsReview() {
        var result = PatientMatcher.match(bob(null, "AB1"), List.of(jane("P1", "AB1")));

        assertEquals(PatientMatcher.Decision.REVIEW, result.decision());
        assertTrue(result.candidates().getFirst().sameId());
    }

    @Test
    void sameIhiAndOneFieldNeedsReview() {
        var incoming = patient(null, "Bob Ray", DOB, null, null, "AB1");

        assertDecision("REVIEW", incoming, jane("P1", "AB1"));
    }

    @Test
    void differentIhiAndNoFieldsIsNoMatch() {
        assertDecision("NO_MATCH", bob(null, "AB2"), jane("P1", "AB1"));
    }

    @Test
    void sameIhiSurvivesConflictOnOtherRecord() {
        var incoming = bob(null, "AB1");
        var sameIhi = jane("P1", "AB1");
        var otherIhi = jane("P1", "AB2");

        assertDecision("REVIEW", incoming, otherIhi, sameIhi);
        assertDecision("REVIEW", incoming, sameIhi, otherIhi);
    }

    @Test
    void ihiHeldByAnotherPersonNeedsReview() {
        assertDecision("REVIEW", jane(null, "AB1"), JANE, bob("P2", "AB1"));
    }

    // --- Normalization ---

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Doe,  JOSÉ    | jose doe",
            "O’Brien-Smith | obrien smith",
            "o'brien smith | obrien smith"
    })
    void names(String input, String expected) {
        assertEquals(expected, PatientMatcher.normalizeName(input));
    }

    // no expected value = not a usable phone number
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "+61 491 570 006      | 61491570006",
            "0011 61 491 570 006  | 61491570006",
            "0061 491 570 006     | 61491570006",
            "0491-570-006         | 61491570006",
            "61491570006          | 61491570006",
            "+61 (0)491 570 006   | 61491570006",
            "(02) 5550 1234       | 61255501234",
            "+61 2 5550 1234      | 61255501234",
            "0011 44 7700 900123  | 447700900123",
            "12345                |"
    })
    void phones(String input, String expected) {
        assertEquals(expected, PatientMatcher.normalizePhone(input));
    }

    @Test
    void emails() {
        assertEquals("j@example.com", PatientMatcher.normalizeEmail(" J@Example.COM "));
        assertNull(PatientMatcher.normalizeEmail("unknown"));
    }

    // --- Helpers ---

    static void assertDecision(String expected, PatientMatcher.Patient incoming,
                               PatientMatcher.Patient... existing) {
        var result = PatientMatcher.match(incoming, List.of(existing));

        assertEquals(expected, result.decision().name());
    }

    static PatientMatcher.Patient jane(String personId, String ihi) {
        return patient(personId, "Jane Doe", DOB, PHONE, EMAIL, ihi);
    }

    // nothing in common with Jane
    static PatientMatcher.Patient bob(String personId, String ihi) {
        return patient(personId, "Bob Ray", OTHER_DOB, OTHER_PHONE, OTHER_EMAIL, ihi);
    }

    static PatientMatcher.Patient patient(String personId, String name, LocalDate dob,
                                          String phone, String email, String ihi) {
        Set<String> phones = phone == null ? null : Set.of(phone);
        Set<String> emails = email == null ? null : Set.of(email);
        return new PatientMatcher.Patient(personId, name, dob, phones, emails, ihi);
    }
}
