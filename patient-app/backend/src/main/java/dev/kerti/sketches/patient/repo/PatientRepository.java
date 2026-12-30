package dev.kerti.sketches.patient.repo;

import dev.kerti.sketches.patient.model.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

    @Query(value = "select nextval('patient_pid_seq')", nativeQuery = true)
    long nextPidNumber();

    @Query("""
            select p from Patient p
            where lower(p.pid) like :pattern escape '\\'
                or lower(concat(p.firstName, ' ' , p.lastName)) like :pattern escape '\\'
                or lower(concat(p.lastName, ' ', p.firstName)) like :pattern escape '\\'
            """)
    Page<Patient> search(String pattern, Pageable pageable);
}
