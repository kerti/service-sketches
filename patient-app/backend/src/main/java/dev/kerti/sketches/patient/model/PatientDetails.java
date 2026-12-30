package dev.kerti.sketches.patient.model;

import dev.kerti.sketches.patient.enums.Gender;
import dev.kerti.sketches.patient.enums.State;

import java.time.LocalDate;

public record PatientDetails(String firstName, String lastName, LocalDate dateOfBirth, Gender gender, String phone,
                             String address, String suburb, State state, String postcode) {
}
