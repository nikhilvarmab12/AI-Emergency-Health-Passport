package com.ehp.backend.patient.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.dto.PatientFamilyRecordRequest;
import com.ehp.backend.patient.dto.PatientFamilyRecordResponse;
import com.ehp.backend.patient.entity.PatientFamilyRecord;
import com.ehp.backend.patient.repository.PatientFamilyRecordRepository;
import com.ehp.backend.patient.service.PatientFamilyRecordService;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PatientFamilyRecordServiceImpl implements PatientFamilyRecordService {
    private final PatientFamilyRecordRepository records;
    private final UserRepository users;

    @Override @Transactional(readOnly = true)
    public List<PatientFamilyRecordResponse> list(String email) {
        User owner = owner(email);
        return records.findByPatientIdOrderByCreatedAtDesc(owner.getId()).stream().map(this::toResponse).toList();
    }

    @Override @Transactional
    public PatientFamilyRecordResponse create(String email, PatientFamilyRecordRequest request) {
        PatientFamilyRecord record = new PatientFamilyRecord();
        record.setPatient(owner(email));
        apply(record, request);
        return toResponse(records.save(record));
    }

    @Override @Transactional
    public PatientFamilyRecordResponse update(String email, Long id, PatientFamilyRecordRequest request) {
        User owner = owner(email);
        PatientFamilyRecord record = records.findByIdAndPatientId(id, owner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Family health record not found"));
        apply(record, request);
        return toResponse(records.save(record));
    }

    @Override @Transactional
    public void delete(String email, Long id) {
        User owner = owner(email);
        PatientFamilyRecord record = records.findByIdAndPatientId(id, owner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Family health record not found"));
        records.delete(record);
    }

    private User owner(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void apply(PatientFamilyRecord r, PatientFamilyRecordRequest request) {
        r.setMemberName(request.getMemberName().trim());
        r.setRelationship(request.getRelationship().trim());
        r.setDateOfBirth(request.getDateOfBirth());
        r.setBloodGroup(clean(request.getBloodGroup()));
        r.setMedicalConditions(clean(request.getMedicalConditions()));
        r.setAllergies(clean(request.getAllergies()));
        r.setNotes(clean(request.getNotes()));
    }

    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private PatientFamilyRecordResponse toResponse(PatientFamilyRecord r) {
        return PatientFamilyRecordResponse.builder().id(r.getId()).memberName(r.getMemberName())
                .relationship(r.getRelationship()).dateOfBirth(r.getDateOfBirth()).bloodGroup(r.getBloodGroup())
                .medicalConditions(r.getMedicalConditions()).allergies(r.getAllergies()).notes(r.getNotes())
                .createdAt(r.getCreatedAt()).updatedAt(r.getUpdatedAt()).build();
    }
}
