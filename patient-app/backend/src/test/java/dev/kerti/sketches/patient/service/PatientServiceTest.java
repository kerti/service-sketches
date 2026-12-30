package dev.kerti.sketches.patient.service;

import dev.kerti.sketches.patient.exception.InvalidInputException;
import dev.kerti.sketches.patient.exception.PatientNotFoundException;
import dev.kerti.sketches.patient.exception.StaleVersionException;
import dev.kerti.sketches.patient.model.Patient;
import dev.kerti.sketches.patient.model.Pid;
import dev.kerti.sketches.patient.repo.PatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;

import java.util.List;
import java.util.Optional;

import static dev.kerti.sketches.patient.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock
    private PatientRepository repository;

    @InjectMocks
    private PatientService service;

    @Test
    void createGeneratesPidAndCleansInput() {
        when(repository.nextPidNumber()).thenReturn(42L);
        saveReturnsItsArgument();

        Patient created = service.create(details(" Jane ", "Doe"));

        assertThat(created.getPid()).isEqualTo(Pid.of(42));
        assertThat(created.getFirstName()).isEqualTo("Jane");
        assertThat(created.getPhone()).isEqualTo("0491570006");
    }

    @Test
    void updateChangesPatient() {
        when(repository.findById(ID)).thenReturn(Optional.of(patient(3)));
        saveReturnsItsArgument();

        Patient updated = service.update(ID, 3L, details("Janet", "Doe"));

        assertThat(updated.getFirstName()).isEqualTo("Janet");
    }

    @Test
    void updateRejectsStaleVersion() {
        when(repository.findById(ID)).thenReturn(Optional.of(patient(3)));

        assertThatThrownBy(() -> service.update(ID, 2L, details("Janet", "Doe")))
                .isInstanceOf(StaleVersionException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateRejectsMissingVersion() {
        when(repository.findById(ID)).thenReturn(Optional.of(patient(3)));

        assertThatThrownBy(() -> service.update(ID, null, details("Janet", "Doe")))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("version is required");

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void unknownPatientIsNotFound() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(ID)).isInstanceOf(PatientNotFoundException.class);
        assertThatThrownBy(() -> service.update(ID, 0L, details("Jane", "Doe")))
                .isInstanceOf(PatientNotFoundException.class);
        assertThatThrownBy(() -> service.delete(ID)).isInstanceOf(PatientNotFoundException.class);

        verify(repository, never()).delete(any());
    }

    @Test
    void deleteRemovesPatient() {
        Patient patient = patient(0);
        when(repository.findById(ID)).thenReturn(Optional.of(patient));

        service.delete(ID);

        verify(repository).delete(patient);
    }

    @Test
    void blankSearchListsAllWithStableSort() {
        Pageable requested = PageRequest.of(2, 5, Sort.by("lastName"));
        Pageable stable = PageRequest.of(2, 5, Sort.by("lastName", "pid"));
        Page<Patient> page = new PageImpl<>(List.of(patient(0)));
        when(repository.findAll(stable)).thenReturn(page);

        assertThat(service.search("  ", requested)).isEqualTo(page);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "JANE   Doe | %jane doe%",
            "Doe, Jane  | %doe jane%",
            "50%_\\     | %50\\%\\_\\\\%"
    })
    void searchTermIsNormalizedAndEscaped(String input, String pattern) {
        when(repository.search(any(), any())).thenReturn(Page.empty());

        service.search(input, PageRequest.of(0, 10));

        verify(repository).search(eq(pattern), any());
    }

    @Test
    void unknownSortFieldIsRejected() {
        Pageable sortedByVersion = PageRequest.of(0, 10, Sort.by("version"));

        assertThatThrownBy(() -> service.search("", sortedByVersion))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("Cannot sort by version");

        verifyNoInteractions(repository);
    }

    void saveReturnsItsArgument() {
        when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }
}
