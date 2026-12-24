package com.ehp.backend.patient.dto;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientHealthRecordResponse {
    private Long id;
    private String category;
    private String name;
    private String severity;
    private String description;
    private String dosage;
    private String frequency;
    private String labValue;
    private String unit;
    private String referenceRange;
    private Long sourceDocumentId;
    private LocalDate startDate;
    private LocalDate eventDate;
    private String provider;
    private String notes;
    private String source;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
