package dev.kerti.sketches.patient.service;

import dev.kerti.sketches.patient.exception.InvalidInputException;
import dev.kerti.sketches.patient.exception.PatientNotFoundException;
import dev.kerti.sketches.patient.exception.StaleVersionException;
import dev.kerti.sketches.patient.model.Patient;
import dev.kerti.sketches.patient.model.PatientDetails;
import dev.kerti.sketches.patient.model.Pid;
import dev.kerti.sketches.patient.repo.PatientRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class PatientService {

    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "pid", "firstName", "lastName", "dateOfBirth", "gender", "phone", "suburb", "state", "postcode");

    private final PatientRepository repository;

    public PatientService(PatientRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<Patient> search(String text, @NonNull Pageable pageable) {
        checkSortFields(pageable.getSort());
        Pageable stablePageable = withStableSort(pageable);
        String term = normalizeSearchTerm(text);

        if (term.isEmpty()) {
            return repository.findAll(stablePageable);
        }

        String pattern = "%" + escapeLike(term) + "%";
        return repository.search(pattern, stablePageable);
    }

    // make sure the requested sort field is actually sortable
    private void checkSortFields(@NonNull Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidInputException("Cannot sort by " + order.getProperty());
            }
        }
    }

    // make sure PID is always sorted so it breaks ties
    private @NonNull Pageable withStableSort(@NonNull Pageable pageable) {
        Sort stableSort = pageable.getSort().and(Sort.by("pid"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), stableSort);
    }

    // normalizing means going all-lowercase and removing commas
    // so "Doe, Jane" becomes "doe jane"
    private @NonNull String normalizeSearchTerm(String text) {
        if (text == null) {
            return "";
        }

        return text.replace(',', ' ')
                .strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    // properly escape LIKE chars for the search term
    private @NonNull String escapeLike(@NonNull String term) {
        return term.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    @Transactional(readOnly = true)
    public Patient get(UUID id) {
        return findPatient(id);
    }

    private @NonNull Patient findPatient(UUID id) {
        return repository.findById(id).orElseThrow(PatientNotFoundException::new);
    }

    public Patient create(PatientDetails details) {
        String pid = Pid.of(repository.nextPidNumber());
        return repository.saveAndFlush(new Patient(pid, details));
    }

    public Patient update(UUID id, Long version, PatientDetails details) {
        Patient patient = findPatient(id);
        checkVersion(version, patient);
        patient.update(details);
        // flush so the returned patient has new version
        return repository.saveAndFlush(patient);
    }

    private void checkVersion(Long version, Patient patient) {
        if (version == null) {
            throw new InvalidInputException("version is required");
        }
        if (!version.equals(patient.getVersion())) {
            throw new StaleVersionException();
        }
    }

    public void delete(UUID id) {
        repository.delete(findPatient(id));
    }
}
