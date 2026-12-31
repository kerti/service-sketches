import java.text.Normalizer;
import java.time.LocalDate;
import java.util.*;
import java.util.function.UnaryOperator;

/** Run: java PatientMatcher.java */
public class PatientMatcher {

    enum Decision { NO_MATCH, REVIEW, AUTO_MATCH }   // weakest to strongest

    enum Field { NAME, DOB, PHONE, EMAIL }

    // personId: PRIMARY person, null if incoming. nationalId: IHI.
    record Patient(String personId, String name, LocalDate dob,
                   Set<String> phones, Set<String> emails, String nationalId) {}

    // sameId, idConflict: the IHIs are equal, or both present and different
    record Candidate(String personId, Set<Field> matched, boolean sameId, boolean idConflict) {

        Decision decision() {
            return decide(matched, sameId, idConflict);
        }
    }

    record Result(Decision decision, List<Candidate> candidates) {}

    static final String DEFAULT_COUNTRY_CODE = "61";   // Australia
    static final int MIN_PHONE_DIGITS = 7;

    // --- Matching ---

    static Result match(Patient incoming, Collection<Patient> existing) {
        // a person may have many records
        Map<String, Candidate> byPerson = new LinkedHashMap<>();
        for (Patient patient : existing) {
            Objects.requireNonNull(patient.personId(), "personId");
            Candidate candidate = compare(incoming, patient);
            byPerson.merge(patient.personId(), candidate, PatientMatcher::combine);
        }

        List<Candidate> strongestFirst = byPerson.values().stream()
                .filter(candidate -> candidate.decision() != Decision.NO_MATCH)
                .sorted(Comparator.comparing(Candidate::decision).reversed())
                .toList();
        return new Result(decideOverall(strongestFirst), strongestFirst);
    }

    static Candidate compare(Patient incoming, Patient existing) {
        String incomingId = normalizeId(incoming.nationalId());
        String existingId = normalizeId(existing.nationalId());
        boolean bothHaveId = incomingId != null && existingId != null;
        boolean sameId = same(incomingId, existingId);
        boolean idConflict = bothHaveId && !sameId;

        return new Candidate(existing.personId(), matchedFields(incoming, existing), sameId, idConflict);
    }

    private static Set<Field> matchedFields(Patient a, Patient b) {
        Set<Field> matched = EnumSet.noneOf(Field.class);
        if (same(normalizeName(a.name()), normalizeName(b.name()))) {
            matched.add(Field.NAME);
        }
        if (same(a.dob(), b.dob())) {
            matched.add(Field.DOB);
        }
        if (overlap(a.phones(), b.phones(), PatientMatcher::normalizePhone)) {
            matched.add(Field.PHONE);
        }
        if (overlap(a.emails(), b.emails(), PatientMatcher::normalizeEmail)) {
            matched.add(Field.EMAIL);
        }
        return matched;
    }

    // for one person
    static Decision decide(Set<Field> matched, boolean sameId, boolean idConflict) {
        if (matched.size() < 2) {
            return sameId ? Decision.REVIEW : Decision.NO_MATCH;
        }
        if (isStrong(matched) && !idConflict) {
            return Decision.AUTO_MATCH;
        }
        return Decision.REVIEW;
    }

    // name + date of birth + (phone or email)
    private static boolean isStrong(Set<Field> matched) {
        boolean hasNameAndDob = matched.contains(Field.NAME) && matched.contains(Field.DOB);
        boolean hasContact = matched.contains(Field.PHONE) || matched.contains(Field.EMAIL);
        return hasNameAndDob && hasContact;
    }

    // across all people found
    private static Decision decideOverall(List<Candidate> candidates) {
        if (candidates.isEmpty()) {
            return Decision.NO_MATCH;
        }

        int autoMatches = 0;
        boolean someoneElseHasSameId = false;
        for (Candidate candidate : candidates) {
            if (candidate.decision() == Decision.AUTO_MATCH) {
                autoMatches++;
            } else if (candidate.sameId()) {
                someoneElseHasSameId = true;
            }
        }

        boolean isClear = autoMatches == 1 && !someoneElseHasSameId;
        return isClear ? Decision.AUTO_MATCH : Decision.REVIEW;
    }

    // two records of one person: best match wins, ID flags stick
    private static Candidate combine(Candidate a, Candidate b) {
        return new Candidate(
                a.personId(),
                strongerMatch(a.matched(), b.matched()),
                a.sameId() || b.sameId(),
                a.idConflict() || b.idConflict());
    }

    private static Set<Field> strongerMatch(Set<Field> a, Set<Field> b) {
        if (isStrong(a) != isStrong(b)) {
            return isStrong(a) ? a : b;
        }
        return a.size() >= b.size() ? a : b;
    }

    // --- Normalization: null = missing, never matches ---

    // "Doe, José" -> "jose doe"
    static String normalizeName(String name) {
        if (name == null) {
            return null;
        }
        String firstNameFirst = name.replaceFirst("^([^,]*),([^,]*)$", "$2 $1");
        // NFD splits "é" into "e" and an accent
        String normalized = Normalizer.normalize(firstNameFirst, Normalizer.Form.NFD)
                .replaceAll("[\\p{InCombiningDiacriticalMarks}'’]", "")
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ")
                .strip()
                .toLowerCase(Locale.ROOT);
        return emptyToNull(normalized);
    }

    // "0491 570 006", "+61 491 570 006", "0011 61 491 570 006" -> "61491570006"
    static String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String digits = phone.replace("(0)", "").replaceAll("\\D", "");
        boolean isInternational = phone.strip().startsWith("+");
        if (!isInternational) {
            digits = toInternational(digits);
        }
        return digits.length() < MIN_PHONE_DIGITS ? null : digits;
    }

    private static String toInternational(String digits) {
        if (digits.startsWith("00")) {
            return digits.replaceFirst("^00(11)?", "");   // dialling prefix: 00 or 0011
        }
        return digits.replaceFirst("^0", DEFAULT_COUNTRY_CODE);
    }

    static String normalizeEmail(String email) {
        if (email == null || !email.contains("@")) {
            return null;
        }
        return email.strip().toLowerCase(Locale.ROOT);
    }

    // "ab-1" -> "AB1"
    static String normalizeId(String id) {
        if (id == null) {
            return null;
        }
        String lettersAndDigits = id.replaceAll("[^\\p{L}\\p{N}]", "");
        return emptyToNull(lettersAndDigits.toUpperCase(Locale.ROOT));
    }

    private static String emptyToNull(String text) {
        return text.isEmpty() ? null : text;
    }

    private static boolean same(Object a, Object b) {
        return a != null && a.equals(b);
    }

    private static boolean overlap(Set<String> a, Set<String> b, UnaryOperator<String> normalize) {
        Set<String> normalizedA = normalizeAll(a, normalize);
        Set<String> normalizedB = normalizeAll(b, normalize);
        return !Collections.disjoint(normalizedA, normalizedB);
    }

    private static Set<String> normalizeAll(Set<String> values, UnaryOperator<String> normalize) {
        Set<String> normalized = new HashSet<>();
        if (values == null) {
            return normalized;
        }
        for (String value : values) {
            String result = normalize.apply(value);
            if (result != null) {
                normalized.add(result);
            }
        }
        return normalized;
    }

    // --- Samples (invented data) ---

    public static void main(String[] args) {
        var jane = sample("P-001", "Jane Doe", "1990-04-12", "+61 491 570 006", "jane.doe@example.com");

        print("Sample 1: same patient, different formatting", jane,
                sample(null, "DOE, Jane", "1990-04-12", "0491 570 006", " Jane.Doe@Example.com "));
        print("Sample 2: twin sharing the family's phone and email", jane,
                sample(null, "Emma Doe", "1990-04-12", "0491570006", "jane.doe@example.com"));
        print("Bonus: unrelated person with the same name", jane,
                sample(null, "Jane Doe", "1975-09-30", "0491 570 156", "jd75@example.com"));
    }

    private static Patient sample(String personId, String name, String dob, String phone, String email) {
        return new Patient(personId, name, LocalDate.parse(dob), Set.of(phone), Set.of(email), null);
    }

    private static void print(String title, Patient existing, Patient incoming) {
        Result result = match(incoming, List.of(existing));
        System.out.println(title);
        System.out.println("  -> " + result.decision());
        for (Candidate candidate : result.candidates()) {
            System.out.println("     " + candidate.personId() + " matched on " + candidate.matched());
        }
    }
}
