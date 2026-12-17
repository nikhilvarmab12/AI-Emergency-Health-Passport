package com.ehp.backend.patient.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.dto.PatientHealthRecordRequest;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientHealthRecordServiceImplTest {
    @Mock PatientHealthRecordRepository records;
    @Mock UserRepository users;
    @InjectMocks PatientHealthRecordServiceImpl service;

    @Test
    void createAssociatesRecordWithAuthenticatedOwnerAndMarksItPatientEntered() {
        User owner = User.builder().id(8L).email("owner@example.test").build();
        when(users.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(records.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PatientHealthRecordRequest request = PatientHealthRecordRequest.builder()
                .category("allergy").name("Pollen").severity("Moderate")
                .description("Seasonal reaction").build();

        service.create(owner.getEmail(), request);
        PatientHealthRecord saved = captureSaved();

        assertNotNull(saved);
        assertSame(owner, saved.getUser());
        assertEquals("ALLERGY", saved.getCategory());
        assertEquals("PATIENT_ENTERED", saved.getSource());
        verify(records).save(saved);
    }

    @Test
    void updateCannotAccessAnotherPatientsRecord() {
        User owner = User.builder().id(8L).email("owner@example.test").build();
        when(users.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(records.findByIdAndUserId(99L, owner.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.update(owner.getEmail(), 99L,
                PatientHealthRecordRequest.builder().category("ALLERGY").name("Pollen").build()));
        verify(records, never()).save(any());
        verify(records, never()).delete(any());
    }

    @Test
    void updatingDocumentApprovedRecordMarksItEditedAndPreservesOriginalDocumentReference() {
        User owner = User.builder().id(8L).email("owner@example.test").build();
        PatientHealthRecord record = PatientHealthRecord.builder()
                .id(91L)
                .user(owner)
                .category("ALLERGY")
                .name("Penicillin")
                .source("DOCUMENT_APPROVED")
                .sourceDocumentId(42L)
                .build();
        when(users.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(records.findByIdAndUserId(record.getId(), owner.getId())).thenReturn(Optional.of(record));
        when(records.save(record)).thenAnswer(invocation -> invocation.getArgument(0));
        PatientHealthRecordRequest request = PatientHealthRecordRequest.builder()
                .category("ALLERGY")
                .name("Amoxicillin")
                .build();

        var response = service.update(owner.getEmail(), record.getId(), request);

        assertEquals("Amoxicillin", response.getName());
        assertEquals("DOCUMENT_APPROVED_EDITED", response.getSource());
        assertEquals(42L, response.getSourceDocumentId());
        assertEquals("DOCUMENT_APPROVED_EDITED", record.getSource());
        assertEquals(42L, record.getSourceDocumentId());
        verify(records).save(record);
    }

    @Test
    void updatingPatientEnteredRecordKeepsPatientEnteredProvenance() {
        User owner = User.builder().id(8L).email("owner@example.test").build();
        PatientHealthRecord record = PatientHealthRecord.builder()
                .id(92L)
                .user(owner)
                .category("ALLERGY")
                .name("Pollen")
                .source("PATIENT_ENTERED")
                .build();
        when(users.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(records.findByIdAndUserId(record.getId(), owner.getId())).thenReturn(Optional.of(record));
        when(records.save(record)).thenAnswer(invocation -> invocation.getArgument(0));
        PatientHealthRecordRequest request = PatientHealthRecordRequest.builder()
                .category("ALLERGY")
                .name("Seasonal pollen")
                .build();

        var response = service.update(owner.getEmail(), record.getId(), request);

        assertEquals("PATIENT_ENTERED", response.getSource());
        assertNull(response.getSourceDocumentId());
    }

    private PatientHealthRecord captureSaved() {
        var captor = org.mockito.ArgumentCaptor.forClass(PatientHealthRecord.class);
        verify(records).save(captor.capture());
        return captor.getValue();
    }
}
