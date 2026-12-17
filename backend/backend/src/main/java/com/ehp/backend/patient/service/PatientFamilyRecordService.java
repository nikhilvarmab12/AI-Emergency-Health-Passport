package com.ehp.backend.patient.service;

import com.ehp.backend.patient.dto.PatientFamilyRecordRequest;
import com.ehp.backend.patient.dto.PatientFamilyRecordResponse;
import java.util.List;

public interface PatientFamilyRecordService {
    List<PatientFamilyRecordResponse> list(String email);
    PatientFamilyRecordResponse create(String email, PatientFamilyRecordRequest request);
    PatientFamilyRecordResponse update(String email, Long id, PatientFamilyRecordRequest request);
    void delete(String email, Long id);
}
