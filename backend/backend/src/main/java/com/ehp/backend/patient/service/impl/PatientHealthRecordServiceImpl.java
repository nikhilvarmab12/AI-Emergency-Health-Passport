package com.ehp.backend.patient.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.dto.PatientHealthRecordRequest;
import com.ehp.backend.patient.dto.PatientHealthRecordResponse;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.patient.service.PatientHealthRecordService;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PatientHealthRecordServiceImpl implements PatientHealthRecordService {
    private static final Set<String> CATEGORIES = Set.of("ALLERGY", "MEDICATION", "CONDITION", "SURGERY", "LAB_RESULT");
    private final PatientHealthRecordRepository records;
    private final UserRepository users;

    @Override
    @Transactional(readOnly = true)
    public List<PatientHealthRecordResponse> list(String email, String category) {
        User owner = owner(email);
        List<PatientHealthRecord> found;
        if (category == null || category.isBlank()) {
            found = records.findByUserIdOrderByCreatedAtDesc(owner.getId());
        } else {
            String normalized = category.trim().toUpperCase();
            if (!CATEGORIES.contains(normalized)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown medical history category.");
            }
            found = records.findByUserIdAndCategoryIgnoreCaseOrderByCreatedAtDesc(owner.getId(), normalized);
        }
        return found.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public PatientHealthRecordResponse create(String email, PatientHealthRecordRequest request) {
        PatientHealthRecord record = new PatientHealthRecord();
        record.setUser(owner(email));
        apply(record, request);
        record.setSource("PATIENT_ENTERED");
        record.setLabValue(clean(request.getLabValue()));
        record.setUnit(clean(request.getUnit()));
        record.setReferenceRange(clean(request.getReferenceRange()));
        record.setSourceDocumentId(null);
        return toResponse(records.save(record));
    }

    @Override
    @Transactional
    public PatientHealthRecordResponse update(String email, Long id, PatientHealthRecordRequest request) {
        User owner = owner(email);
        PatientHealthRecord record = records.findByIdAndUserId(id, owner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Health history entry not found"));
        apply(record, request);
        if ("DOCUMENT_APPROVED".equalsIgnoreCase(record.getSource())) {
            record.setSource("DOCUMENT_APPROVED_EDITED");
        }
        return toResponse(records.save(record));
    }

    @Override
    @Transactional
    public void delete(String email, Long id) {
        User owner = owner(email);
        PatientHealthRecord record = records.findByIdAndUserId(id, owner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Health history entry not found"));
        records.delete(record);
    }

    private User owner(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void apply(PatientHealthRecord record, PatientHealthRecordRequest request) {
        String category = request.getCategory().trim().toUpperCase();
        if (!CATEGORIES.contains(category)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown medical history category.");
        }
        record.setCategory(category);
        record.setName(request.getName().trim());
        record.setSeverity(clean(request.getSeverity()));
        record.setDescription(clean(request.getDescription()));
        record.setDosage(clean(request.getDosage()));
        record.setFrequency(clean(request.getFrequency()));
        record.setLabValue(clean(request.getLabValue()));
        record.setUnit(clean(request.getUnit()));
        record.setReferenceRange(clean(request.getReferenceRange()));
        record.setStartDate(request.getStartDate());
        record.setEventDate(request.getEventDate());
        record.setProvider(clean(request.getProvider()));
        record.setNotes(clean(request.getNotes()));
    }

    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private PatientHealthRecordResponse toResponse(PatientHealthRecord r) {
        return PatientHealthRecordResponse.builder().id(r.getId()).category(r.getCategory()).name(r.getName())
                .severity(r.getSeverity()).description(r.getDescription()).dosage(r.getDosage())
                .frequency(r.getFrequency()).labValue(r.getLabValue()).unit(r.getUnit())
                .referenceRange(r.getReferenceRange()).sourceDocumentId(r.getSourceDocumentId())
                .startDate(r.getStartDate()).eventDate(r.getEventDate())
                .provider(r.getProvider()).notes(r.getNotes()).source(r.getSource())
                .createdAt(r.getCreatedAt()).updatedAt(r.getUpdatedAt()).build();
    }
}
