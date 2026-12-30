package dev.kerti.sketches.patient.controller;

import dev.kerti.sketches.patient.http.PageResponse;
import dev.kerti.sketches.patient.http.PatientRequest;
import dev.kerti.sketches.patient.http.PatientResponse;
import dev.kerti.sketches.patient.service.PatientService;
import jakarta.validation.Valid;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<PatientResponse> search(@RequestParam(defaultValue = "") String search,
                                                @PageableDefault(sort = {"lastName", "firstName"}) Pageable pageable) {
        return PageResponse.of(service.search(search, pageable).map(PatientResponse::of));
    }

    @GetMapping("/{id}")
    public PatientResponse get(@PathVariable UUID id) {
        return PatientResponse.of(service.get(id));
    }

    @PostMapping
    public ResponseEntity<PatientResponse> create(@Valid @RequestBody @NonNull PatientRequest request) {
        PatientResponse created = PatientResponse.of(service.create(request.toDetails()));
        return ResponseEntity.created(URI.create("/api/patients/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public PatientResponse update(@PathVariable UUID id, @Valid @RequestBody @NonNull PatientRequest request) {
        return PatientResponse.of(service.update(id, request.version(), request.toDetails()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
