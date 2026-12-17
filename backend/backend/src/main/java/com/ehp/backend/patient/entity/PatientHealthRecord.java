package com.ehp.backend.patient.entity;

import com.ehp.backend.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "patient_health_records", indexes = {
        @Index(name = "idx_health_record_user_category", columnList = "user_id, category"),
        @Index(name = "idx_health_record_source_document", columnList = "source_document_id")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientHealthRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 24)
    private String category;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(length = 40)
    private String severity;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Column(length = 120)
    private String dosage;
    @Column(length = 120)
    private String frequency;
    private LocalDate startDate;
    private LocalDate eventDate;
    @Column(length = 160)
    private String provider;
    @Column(columnDefinition = "TEXT")
    private String notes;
    @Column(nullable = false, length = 32)
    @Builder.Default
    private String source = "PATIENT_ENTERED";
    @Column(name = "lab_value", length = 120)
    private String labValue;
    @Column(length = 40)
    private String unit;
    @Column(name = "reference_range", length = 120)
    private String referenceRange;
    @Column(name = "source_document_id")
    private Long sourceDocumentId;
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() { createdAt = updatedAt = LocalDateTime.now(); }
    @PreUpdate
    void onUpdate() { updatedAt = LocalDateTime.now(); }
}
