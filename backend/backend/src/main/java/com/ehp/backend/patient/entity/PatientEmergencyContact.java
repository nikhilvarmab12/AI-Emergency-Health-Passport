package com.ehp.backend.patient.entity;

import com.ehp.backend.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "patient_emergency_contacts", indexes = {
        @Index(name = "idx_emergency_contact_user", columnList = "user_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_patient_contact_phone", columnNames = {"user_id", "phone_number"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PatientEmergencyContact {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User patient;
    @Column(nullable = false, length = 120)
    private String contactName;
    @Column(nullable = false, length = 60)
    private String relationship;
    @Column(nullable = false, length = 24)
    private String phoneNumber;
    @Column(length = 254)
    private String email;
    @Column(nullable = false)
    @Builder.Default
    private boolean primaryContact = false;
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() { createdAt = updatedAt = LocalDateTime.now(); }
    @PreUpdate
    void onUpdate() { updatedAt = LocalDateTime.now(); }
}
