package com.ehp.backend.patient.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientEmergencyContactResponse {
    private Long id;
    private String contactName;
    private String relationship;
    private String phoneNumber;
    private String email;
    private boolean primaryContact;
    private boolean legacyProfileContact;
    private LocalDateTime createdAt;
}
