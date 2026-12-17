package com.ehp.backend.documents.dto;

import com.ehp.backend.documents.entity.PatientDocumentCategory;
import com.ehp.backend.documents.entity.PatientDocumentStatus;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class PatientDocumentResponse {
    Long id;
    String originalFilename;
    String contentType;
    long sizeBytes;
    PatientDocumentCategory category;
    String description;
    PatientDocumentStatus status;
    String processingMessage;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
    long extractionCount;
    boolean aiProviderAvailable;
    String extractionMode;
}
