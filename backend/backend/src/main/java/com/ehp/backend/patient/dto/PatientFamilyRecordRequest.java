package com.ehp.backend.patient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientFamilyRecordRequest {
    @NotBlank @Size(max = 120)
    private String memberName;
    @NotBlank @Size(max = 60)
    private String relationship;
    @Past
    private LocalDate dateOfBirth;
    @Pattern(regexp = "^$|^(A[+-]|B[+-]|AB[+-]|O[+-]|Unknown)$")
    private String bloodGroup;
    @Size(max = 10000)
    private String medicalConditions;
    @Size(max = 10000)
    private String allergies;
    @Size(max = 10000)
    private String notes;
}
