package com.ehp.backend.patient.controller;

import com.ehp.backend.patient.dto.PatientEmergencyContactRequest;
import com.ehp.backend.patient.dto.PatientEmergencyContactResponse;
import com.ehp.backend.patient.service.PatientEmergencyContactService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/patients/emergency-contacts")
@RequiredArgsConstructor
public class PatientEmergencyContactController {
    private final PatientEmergencyContactService service;

    @GetMapping
    public List<PatientEmergencyContactResponse> list(Authentication auth) {
        return service.list(auth.getName());
    }

    @PostMapping
    public ResponseEntity<PatientEmergencyContactResponse> create(Authentication auth,
            @Valid @RequestBody PatientEmergencyContactRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(auth.getName(), request));
    }

    @PutMapping("/{id}")
    public PatientEmergencyContactResponse update(Authentication auth, @PathVariable Long id,
            @Valid @RequestBody PatientEmergencyContactRequest request) {
        return service.update(auth.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        service.delete(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
