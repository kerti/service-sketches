package dev.kerti.sketches.patient.http;

import dev.kerti.sketches.patient.enums.Gender;
import dev.kerti.sketches.patient.enums.State;
import dev.kerti.sketches.patient.model.PatientDetails;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record PatientRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotNull @PastOrPresent
        LocalDate dateOfBirth,
        @NotNull
        Gender gender,
        @NotNull @Pattern(regexp = PHONE, message = "must be an Australian phone number") String phone,
        @NotBlank @Size(max = 200) String address,
        @NotBlank @Size(max = 100) String suburb,
        @NotNull State state,
        @NotNull @Pattern(regexp = POSTCODE, message = "must be 4 digits") String postcode,
        Long version) {

    // set in code so it's flexible if we want to change it
    static final String POSTCODE = "\\d{4}";
    // 0491 570 006, (02) 5550 1234, +61 491 570 006
    static final String PHONE = "(\\+61[ -]?|\\(?0)[2-478]\\)?([ -]?\\d){8}";

    public PatientDetails toDetails() {
        return new PatientDetails(firstName, lastName, dateOfBirth, gender, phone, address, suburb, state, postcode);
    }
}
