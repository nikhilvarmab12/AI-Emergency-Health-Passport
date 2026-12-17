package com.ehp.backend.patient.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientEmergencyContactRequest {
    @NotBlank @Size(max = 120)
    private String contactName;
    @NotBlank @Size(max = 60)
    private String relationship;
    @NotBlank
    @Pattern(regexp = "^[0-9+\\-() ]{7,24}$", message = "Enter a valid phone number")
    private String phoneNumber;
    @Email @Size(max = 254)
    private String email;
    private boolean primaryContact;
}
