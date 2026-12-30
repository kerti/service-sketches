package dev.kerti.sketches.patient.controller;

import dev.kerti.sketches.patient.enums.Gender;
import dev.kerti.sketches.patient.enums.State;
import dev.kerti.sketches.patient.exception.InvalidInputException;
import dev.kerti.sketches.patient.exception.PatientNotFoundException;
import dev.kerti.sketches.patient.exception.StaleVersionException;
import dev.kerti.sketches.patient.model.Patient;
import dev.kerti.sketches.patient.model.PatientDetails;
import dev.kerti.sketches.patient.service.PatientService;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;

import static dev.kerti.sketches.patient.TestData.*;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PatientController.class)
class PatientControllerTest {

    private static final String URL = "/api/patients";
    private static final String JANE_URL = URL + "/" + ID;
    private static final Patient JANE = patient(0);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PatientService service;

    // --- list ---

    @Test
    void listReturnsPage() throws Exception {
        Pageable pageable = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "lastName"));
        Page<Patient> page = new PageImpl<>(List.of(JANE), pageable, 6);
        when(service.search("doe", pageable)).thenReturn(page);

        mvc.perform(get(URL + "?search=doe&page=1&size=5&sort=lastName,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].pid").value("P00000018"))
                .andExpect(jsonPath("$.content[0].dateOfBirth").value("1990-04-12"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void pageSizeIsCapped() throws Exception {
        when(service.search(any(), any())).thenReturn(Page.empty());

        mvc.perform(get(URL + "?size=5000")).andExpect(status().isOk());

        verify(service).search(eq(""), argThat(pageable -> pageable.getPageSize() == 100));
    }

    @Test
    void invalidInputIs400() throws Exception {
        when(service.search(any(), any())).thenThrow(new InvalidInputException("Cannot sort by version"));

        mvc.perform(get(URL + "?sort=version"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cannot sort by version"));
    }

    // --- get ---

    @Test
    void getReturnsPatient() throws Exception {
        when(service.get(ID)).thenReturn(JANE);

        mvc.perform(get(JANE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Doe"));
    }

    @Test
    void missingPatientIs404() throws Exception {
        when(service.get(ID)).thenThrow(new PatientNotFoundException());

        mvc.perform(get(JANE_URL))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Patient not found"));
    }

    @Test
    void malformedIdIs400() throws Exception {
        mvc.perform(get(URL + "/P00000018")).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // --- create ---

    @Test
    void createReturns201WithLocation() throws Exception {
        when(service.create(any())).thenReturn(JANE);

        postPatient(JSON)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", JANE_URL));

        // every field lands in the right place
        verify(service).create(new PatientDetails(
                "Jane", "Doe", LocalDate.of(1990, 4, 12), Gender.FEMALE,
                "0491 570 006", "1 Example Street", "Darwin City", State.NT, "0800"));
    }

    @Test
    void emptyBodyReportsEveryField() throws Exception {
        postPatient("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(9)));

        verifyNoInteractions(service);
    }

    // field | valid value in JSON | invalid replacement
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "dateOfBirth | 1990-04-12   | 2999-01-01",
            "phone       | 0491 570 006 | 12345",
            "phone       | 0491 570 006 | 0991 570 006",
            "postcode    | 0800         | 800",
            "firstName   | Jane         | ' '"
    })
    void invalidFieldIsRejected(String field, String valid, String invalid) throws Exception {
        postPatient(JSON.replace(quoted(valid), quoted(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"(02) 5550 1234", "+61 2 5550 1234", "+61491570006", "0491-570-006"})
    void phoneFormatsAreAccepted(String phone) throws Exception {
        when(service.create(any())).thenReturn(JANE);

        postPatient(JSON.replace("0491 570 006", phone)).andExpect(status().isCreated());
    }

    @Test
    void unknownStateIsRejected() throws Exception {
        postPatient(JSON.replace(quoted("NT"), quoted("XX"))).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // --- update ---

    @Test
    void updateReturnsPatient() throws Exception {
        when(service.update(eq(ID), eq(0L), any())).thenReturn(JANE);

        putPatient(JSON)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pid").value("P00000018"));
    }

    @Test
    void staleVersionIs409() throws Exception {
        when(service.update(eq(ID), eq(0L), any())).thenThrow(new StaleVersionException());

        putPatient(JSON)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Patient was changed by someone else"));
    }

    @Test
    void simultaneousUpdateIs409() throws Exception {
        when(service.update(eq(ID), eq(0L), any())).thenThrow(new OptimisticLockingFailureException("internal"));

        putPatient(JSON)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Patient was changed by someone else"));
    }

    // --- delete ---

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete(JANE_URL)).andExpect(status().isNoContent());

        verify(service).delete(ID);
    }

    // --- helpers ---

    private @NonNull ResultActions postPatient(String json) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private @NonNull ResultActions putPatient(String json) throws Exception {
        return mvc.perform(put(JANE_URL).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static @NonNull String quoted(String value) {
        return '"' + value + '"';
    }
}
