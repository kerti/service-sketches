package dev.kerti.sketches.patient;

import dev.kerti.sketches.patient.model.Patient;
import dev.kerti.sketches.patient.repo.PatientRepository;
import dev.kerti.sketches.patient.service.PatientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.kerti.sketches.patient.TestData.details;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// real PostgreSQL, needs docker
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PatientIntegrationTest {

    @Autowired
    private PatientService service;

    @Autowired
    private PatientRepository repository;

    @BeforeEach
    void deleteAllPatients() {
        repository.deleteAll();
    }

    @Test
    void createSavesPatient() {
        Patient created = createPatient("Jane", "Doe");

        assertThat(created.getId().version()).isEqualTo(7);
        assertThat(created.getPid()).matches("P\\d{8}");
        assertThat(service.get(created.getId())).usingRecursiveComparison().isEqualTo(created);
    }

    @Test
    void updateSavesChangesAndRaisesVersion() {
        Patient created = createPatient("Jane", "Doe");

        Patient updated = service.update(created.getId(), created.getVersion(), details("Janet", "Doe"));

        assertThat(updated.getFirstName()).isEqualTo("Janet");
        assertThat(updated.getVersion()).isEqualTo(created.getVersion() + 1);
        assertThat(service.get(created.getId())).usingRecursiveComparison().isEqualTo(updated);
    }

    @Test
    void deleteRemovesPatient() {
        Patient created = createPatient("Jane", "Doe");

        service.delete(created.getId());

        assertThat(repository.existsById(created.getId())).isFalse();
    }

    // search text | number of matches
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "jane      | 2",
            "DOE       | 2",
            "jane doe  | 1",
            "Doe, Jane | 1",
            "ane d     | 1",
            "o'b       | 1",
            "zzz       | 0",
            "%         | 0",
            "_         | 0"
    })
    void searchByName(String text, int matches) {
        createPatient("Jane", "Doe");
        createPatient("Jane", "O'Brien");
        createPatient("Bob", "Doe");

        assertThat(search(text)).hasSize(matches);
    }

    @Test
    void searchByPid() {
        Patient jane = createPatient("Jane", "Doe");
        createPatient("Bob", "Ray");

        List<Patient> found = search(jane.getPid().toLowerCase());

        assertThat(found).extracting(Patient::getPid).containsExactly(jane.getPid());
    }

    @Test
    void pagesCoverEveryPatientOnce() {
        for (int i = 0; i < 25; i++) {
            createPatient("Same", "Name");
        }

        List<String> pids = new ArrayList<>();
        for (int pageNumber = 0; pageNumber < 3; pageNumber++) {
            Pageable pageable = PageRequest.of(pageNumber, 10, Sort.by("lastName"));
            Page<Patient> page = service.search("same", pageable);
            assertThat(page.getTotalElements()).isEqualTo(25);
            page.forEach(patient -> pids.add(patient.getPid()));
        }

        assertThat(pids).hasSize(25).doesNotHaveDuplicates();
    }

    @Test
    void simultaneousUpdatesDoNotOverwrite() {
        UUID id = createPatient("Jane", "Doe").getId();

        // both load the same version
        Patient first = repository.findById(id).orElseThrow();
        Patient second = repository.findById(id).orElseThrow();
        first.update(details("First", "Doe"));
        second.update(details("Second", "Doe"));

        repository.saveAndFlush(first);

        assertThatThrownBy(() -> repository.saveAndFlush(second))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(service.get(id).getFirstName()).isEqualTo("First");
    }

    private Patient createPatient(String firstName, String lastName) {
        return service.create(details(firstName, lastName));
    }

    private List<Patient> search(String text) {
        return service.search(text, PageRequest.of(0, 10)).getContent();
    }
}
