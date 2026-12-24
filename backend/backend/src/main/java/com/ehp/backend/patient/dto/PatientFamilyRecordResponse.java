package com.ehp.backend.patient.dto;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientFamilyRecordResponse {
    private Long id;
    private String memberName;
    private String relationship;
    private LocalDate dateOfBirth;
    private String bloodGroup;
    private String medicalConditions;
    private String allergies;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
