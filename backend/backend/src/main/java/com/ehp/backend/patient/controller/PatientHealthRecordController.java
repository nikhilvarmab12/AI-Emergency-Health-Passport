package com.ehp.backend.patient.controller;

import com.ehp.backend.patient.dto.PatientHealthRecordRequest;
import com.ehp.backend.patient.dto.PatientHealthRecordResponse;
import com.ehp.backend.patient.service.PatientHealthRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/patients/medical-history")
@RequiredArgsConstructor
public class PatientHealthRecordController {
    private final PatientHealthRecordService service;

    @GetMapping
    public List<PatientHealthRecordResponse> list(Authentication auth,
            @RequestParam(required = false) String category) {
        return service.list(auth.getName(), category);
    }

    @PostMapping
    public ResponseEntity<PatientHealthRecordResponse> create(Authentication auth,
            @Valid @RequestBody PatientHealthRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(auth.getName(), request));
    }

    @PutMapping("/{id}")
    public PatientHealthRecordResponse update(Authentication auth, @PathVariable Long id,
            @Valid @RequestBody PatientHealthRecordRequest request) {
        return service.update(auth.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        service.delete(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
