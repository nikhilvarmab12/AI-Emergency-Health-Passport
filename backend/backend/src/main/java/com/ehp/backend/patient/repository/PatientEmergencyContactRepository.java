package com.ehp.backend.patient.repository;

import com.ehp.backend.patient.entity.PatientEmergencyContact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PatientEmergencyContactRepository extends JpaRepository<PatientEmergencyContact, Long> {
    List<PatientEmergencyContact> findByPatientIdOrderByPrimaryContactDescIdAsc(Long patientId);
    Optional<PatientEmergencyContact> findByIdAndPatientId(Long id, Long patientId);
    boolean existsByPatientIdAndPhoneNumber(Long patientId, String phoneNumber);
    boolean existsByPatientIdAndPhoneNumberAndIdNot(Long patientId, String phoneNumber, Long id);
}
