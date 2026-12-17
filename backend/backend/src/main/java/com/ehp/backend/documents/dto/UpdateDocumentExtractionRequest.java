package com.ehp.backend.documents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class UpdateDocumentExtractionRequest {
    @NotBlank
    @Size(max = 5000)
    private String extractedValue;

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
}
