package com.ehp.backend.patient.controller;

import com.ehp.backend.patient.dto.PatientFamilyRecordRequest;
import com.ehp.backend.patient.dto.PatientFamilyRecordResponse;
import com.ehp.backend.patient.service.PatientFamilyRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/patients/family-health")
@RequiredArgsConstructor
public class PatientFamilyRecordController {
    private final PatientFamilyRecordService service;

    @GetMapping
    public List<PatientFamilyRecordResponse> list(Authentication auth) {
        return service.list(auth.getName());
    }

    @PostMapping
    public ResponseEntity<PatientFamilyRecordResponse> create(Authentication auth,
            @Valid @RequestBody PatientFamilyRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(auth.getName(), request));
    }

    @PutMapping("/{id}")
    public PatientFamilyRecordResponse update(Authentication auth, @PathVariable Long id,
            @Valid @RequestBody PatientFamilyRecordRequest request) {
        return service.update(auth.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        service.delete(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
