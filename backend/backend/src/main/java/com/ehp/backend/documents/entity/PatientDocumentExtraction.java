package com.ehp.backend.documents.entity;

import com.ehp.backend.patient.entity.PatientHealthRecord;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "patient_document_extractions", indexes = {
        @Index(name = "idx_document_extraction_document", columnList = "document_id, id"),
        @Index(name = "idx_document_extraction_record", columnList = "patient_record_id")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientDocumentExtraction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private PatientDocument document;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ExtractionCategory category;

    @Column(name = "extracted_value", nullable = false, columnDefinition = "TEXT")
    private String extractedValue;

    @Column(length = 120)
    private String dosage;

    @Column(length = 120)
    private String frequency;

    @Column(name = "lab_value", length = 120)
    private String labValue;

    @Column(length = 40)
    private String unit;

    @Column(name = "reference_range", length = 120)
    private String referenceRange;

    @Column(name = "source_page")
    private Integer sourcePage;

    @Column(name = "source_text", columnDefinition = "TEXT")
    private String sourceText;

    @Column(name = "confidence_label", nullable = false, length = 40)
    private String confidenceLabel;

    @Column(length = 500)
    private String warning;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ExtractionReviewStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_record_id")
    private PatientHealthRecord patientRecord;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() { createdAt = updatedAt = LocalDateTime.now(); }

    @PreUpdate
    void onUpdate() { updatedAt = LocalDateTime.now(); }
}
