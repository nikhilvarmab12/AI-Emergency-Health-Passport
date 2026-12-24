package com.ehp.backend.patient.repository;

import com.ehp.backend.patient.entity.PatientFamilyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PatientFamilyRecordRepository extends JpaRepository<PatientFamilyRecord, Long> {
    List<PatientFamilyRecord> findByPatientIdOrderByCreatedAtDesc(Long patientId);
    Optional<PatientFamilyRecord> findByIdAndPatientId(Long id, Long patientId);
}
