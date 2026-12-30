package dev.kerti.sketches.patient.model;

import dev.kerti.sketches.patient.enums.Gender;
import dev.kerti.sketches.patient.enums.State;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.util.UUID;

@Entity
public class Patient {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;
    private String pid;
    private String firstName;
    private String lastName;
    private LocalDate dateOfBirth;
    @Enumerated(EnumType.STRING)
    private Gender gender;
    private String phone;
    private String address;
    private String suburb;
    @Enumerated(EnumType.STRING)
    private State state;
    private String postcode;
    @Version
    private Long version;

    protected Patient() {
    }

    public Patient(String pid, PatientDetails pd) {
        this.pid = pid;
        update(pd);
    }

    public final void update(PatientDetails pd) {
        firstName = pd.firstName().strip();
        lastName = pd.lastName().strip();
        dateOfBirth = pd.dateOfBirth();
        gender = pd.gender();
        phone = normalizePhone(pd.phone());
        address = pd.address().strip();
        suburb = pd.suburb().strip();
        state = pd.state();
        postcode = pd.postcode();
    }

    // normalize a phone number input; for now it only replaces the country code with a leading zero
    // works only with Australian phone number, will need modification if this app's scope expands
    static String normalizePhone(String s) {
        return s.replaceAll("[^0-9+]", "").replaceFirst("^\\+61", "0");
    }

    public UUID getId() {
        return id;
    }

    public String getPid() {
        return pid;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public Gender getGender() {
        return gender;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public String getSuburb() {
        return suburb;
    }

    public State getState() {
        return state;
    }

    public String getPostcode() {
        return postcode;
    }

    public Long getVersion() {
        return version;
    }
}
