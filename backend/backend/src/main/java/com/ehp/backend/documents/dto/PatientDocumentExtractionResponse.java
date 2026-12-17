package com.ehp.backend.documents.dto;

import com.ehp.backend.documents.entity.ExtractionCategory;
import com.ehp.backend.documents.entity.ExtractionReviewStatus;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class PatientDocumentExtractionResponse {
    Long id;
    ExtractionCategory category;
    String extractedValue;
    String dosage;
    String frequency;
    String labValue;
    String unit;
    String referenceRange;
    Integer sourcePage;
    String sourceText;
    String confidenceLabel;
    String warning;
    ExtractionReviewStatus status;
    Long patientRecordId;
    LocalDateTime createdAt;
}
