package dev.kerti.sketches.patient;

import dev.kerti.sketches.patient.enums.Gender;
import dev.kerti.sketches.patient.enums.State;
import dev.kerti.sketches.patient.model.Patient;
import dev.kerti.sketches.patient.model.PatientDetails;
import org.jspecify.annotations.NonNull;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.UUID;

public class TestData {

    public static final UUID ID = UUID.fromString("0197a3c2-7e41-7b06-8000-000000000001");

    public static @NonNull PatientDetails details(String firstName, String lastName) {
        return new PatientDetails(
                firstName, lastName, LocalDate.of(1990, 4, 12), Gender.FEMALE,
                "+61 491 570 006", "1 Example Street", "Darwin City", State.NT, "0800");

    }

    public static @NonNull Patient patient(long version) {
        Patient p = new Patient("P00000018", details("Jane", "Doe"));
        ReflectionTestUtils.setField(p, "id", ID);
        ReflectionTestUtils.setField(p, "version", version);
        return p;
    }

    public static final String JSON = """
            {"firstName": "Jane", "lastName": "Doe", "dateOfBirth": "1990-04-12", "gender": "FEMALE",
             "phone": "0491 570 006", "address": "1 Example Street", "suburb": "Darwin City",
             "state": "NT", "postcode": "0800", "version": 0}""";
}
