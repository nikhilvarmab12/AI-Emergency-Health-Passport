package com.ehp.backend.patient.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientProfileRequest {

    @Size(max = 120, message = "Full name must be 120 characters or fewer")
    private String fullName;

    @Pattern(regexp = "^$|^[0-9+\\-() ]{7,20}$", message = "Invalid phone number")
    private String phoneNumber;

    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Size(max = 40)
    private String gender;

    @Pattern(regexp = "^$|^(A[+-]|B[+-]|AB[+-]|O[+-]|Unknown)$", message = "Select a valid blood group")
    private String bloodGroup;

    @DecimalMin(value = "20.0", message = "Height must be at least 20 cm")
    @DecimalMax(value = "300.0", message = "Height must be 300 cm or less")
    private Double heightCm;

    @DecimalMin(value = "1.0", message = "Weight must be at least 1 kg")
    @DecimalMax(value = "700.0", message = "Weight must be 700 kg or less")
    private Double weightKg;

    @Size(max = 10000)
    private String allergies;

    @Size(max = 10000)
    private String chronicDiseases;

    @Size(max = 10000)
    private String currentMedications;

    @Size(max = 10000)
    private String previousSurgeries;

    @Size(max = 120)
    private String emergencyContactName;

    @Pattern(
            regexp = "^$|^[0-9+\\-() ]{7,24}$",
            message = "Invalid emergency contact phone number"
    )
    private String emergencyContactPhone;

    @Size(max = 60)
    private String emergencyContactRelation;

    @Size(max = 10000)
    private String medicalNotes;
}
