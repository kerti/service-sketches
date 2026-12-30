package dev.kerti.sketches.patient.http;

import dev.kerti.sketches.patient.enums.Gender;
import dev.kerti.sketches.patient.enums.State;
import dev.kerti.sketches.patient.model.Patient;

import java.time.LocalDate;
import java.util.UUID;

public record PatientResponse(UUID id, String pid, String firstName, String lastName, LocalDate dateOfBirth,
                              Gender gender, String phone, String address, String suburb, State state, String postcode, Long version) {

    public static PatientResponse of(Patient p) {
        return new PatientResponse(p.getId(), p.getPid(), p.getFirstName(), p.getLastName(), p.getDateOfBirth(), p.getGender(),
                p.getPhone(), p.getAddress(), p.getSuburb(), p.getState(), p.getPostcode(), p.getVersion());
    }
}
