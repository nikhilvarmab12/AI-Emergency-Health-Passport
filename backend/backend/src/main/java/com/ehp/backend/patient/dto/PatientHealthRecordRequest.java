package com.ehp.backend.patient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientHealthRecordRequest {
    @NotBlank
    @Pattern(regexp = "(?i)ALLERGY|MEDICATION|CONDITION|SURGERY|LAB_RESULT")
    private String category;
    @NotBlank @Size(max = 160)
    private String name;
    @Size(max = 40)
    private String severity;
    @Size(max = 10000)
    private String description;
    @Size(max = 120)
    private String dosage;
    @Size(max = 120)
    private String frequency;
    @Size(max = 120)
    private String labValue;
    @Size(max = 40)
    private String unit;
    @Size(max = 120)
    private String referenceRange;
    private Long sourceDocumentId;
    @PastOrPresent
    private LocalDate startDate;
    @PastOrPresent
    private LocalDate eventDate;
    @Size(max = 160)
    private String provider;
    @Size(max = 10000)
    private String notes;
}
