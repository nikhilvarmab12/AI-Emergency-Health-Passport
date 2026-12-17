package com.ehp.backend.documents.repository;

import com.ehp.backend.documents.entity.PatientDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PatientDocumentRepository extends JpaRepository<PatientDocument, Long> {
    List<PatientDocument> findByPatientIdOrderByCreatedAtDesc(Long patientId);
    Optional<PatientDocument> findByIdAndPatientId(Long id, Long patientId);
    boolean existsByStorageKey(String storageKey);
    long countByPatientId(Long patientId);
}
