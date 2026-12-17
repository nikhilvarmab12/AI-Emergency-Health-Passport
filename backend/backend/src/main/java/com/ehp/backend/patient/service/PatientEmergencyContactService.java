package com.ehp.backend.patient.service;

import com.ehp.backend.patient.dto.PatientEmergencyContactRequest;
import com.ehp.backend.patient.dto.PatientEmergencyContactResponse;
import java.util.List;

public interface PatientEmergencyContactService {
    List<PatientEmergencyContactResponse> list(String email);
    PatientEmergencyContactResponse create(String email, PatientEmergencyContactRequest request);
    PatientEmergencyContactResponse update(String email, Long id, PatientEmergencyContactRequest request);
    void delete(String email, Long id);
}
