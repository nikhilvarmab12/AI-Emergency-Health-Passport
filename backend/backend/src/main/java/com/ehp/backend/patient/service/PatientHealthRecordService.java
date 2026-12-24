package com.ehp.backend.patient.service;

import com.ehp.backend.patient.dto.PatientHealthRecordRequest;
import com.ehp.backend.patient.dto.PatientHealthRecordResponse;

import java.util.List;

public interface PatientHealthRecordService {
    List<PatientHealthRecordResponse> list(String email, String category);
    PatientHealthRecordResponse create(String email, PatientHealthRecordRequest request);
    PatientHealthRecordResponse update(String email, Long id, PatientHealthRecordRequest request);
    void delete(String email, Long id);
}
