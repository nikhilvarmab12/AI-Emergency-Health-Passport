package com.ehp.backend.documents.repository;

import com.ehp.backend.documents.entity.PatientDocumentExtraction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PatientDocumentExtractionRepository extends JpaRepository<PatientDocumentExtraction, Long> {
    @Query("select e from PatientDocumentExtraction e where e.document.id = :documentId " +
            "and e.document.patient.id = :patientId order by e.id")
    List<PatientDocumentExtraction> findOwnedByDocument(@Param("documentId") Long documentId,
                                                        @Param("patientId") Long patientId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from PatientDocumentExtraction e where e.id = :extractionId " +
            "and e.document.id = :documentId and e.document.patient.id = :patientId")
    Optional<PatientDocumentExtraction> findOwnedForUpdate(@Param("extractionId") Long extractionId,
                                                           @Param("documentId") Long documentId,
                                                           @Param("patientId") Long patientId);

    long countByDocumentId(Long documentId);
}
