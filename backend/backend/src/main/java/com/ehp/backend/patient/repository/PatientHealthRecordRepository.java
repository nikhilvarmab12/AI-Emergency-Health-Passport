package com.ehp.backend.patient.repository;

import com.ehp.backend.patient.entity.PatientHealthRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PatientHealthRecordRepository extends JpaRepository<PatientHealthRecord, Long> {
    List<PatientHealthRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<PatientHealthRecord> findByUserIdAndCategoryIgnoreCaseOrderByCreatedAtDesc(Long userId, String category);
    Optional<PatientHealthRecord> findByIdAndUserId(Long id, Long userId);
    boolean existsByUserIdAndCategoryIgnoreCaseAndNameIgnoreCase(Long userId, String category, String name);
    List<PatientHealthRecord> findBySourceDocumentId(Long sourceDocumentId);
}
