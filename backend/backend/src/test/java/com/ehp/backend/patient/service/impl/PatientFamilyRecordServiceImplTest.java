package com.ehp.backend.patient.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.dto.PatientFamilyRecordRequest;
import com.ehp.backend.patient.entity.PatientFamilyRecord;
import com.ehp.backend.patient.repository.PatientFamilyRecordRepository;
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
class PatientFamilyRecordServiceImplTest {
    @Mock PatientFamilyRecordRepository records;
    @Mock UserRepository users;
    @InjectMocks PatientFamilyRecordServiceImpl service;

    @Test
    void createAssociatesFamilyRecordWithAuthenticatedPatient() {
        User owner = User.builder().id(12L).email("owner@example.test").build();
        when(users.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(records.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PatientFamilyRecordRequest request = PatientFamilyRecordRequest.builder()
                .memberName("Relative").relationship("Sibling").bloodGroup("O+").build();

        service.create(owner.getEmail(), request);

        var captor = org.mockito.ArgumentCaptor.forClass(PatientFamilyRecord.class);
        verify(records).save(captor.capture());
        assertSame(owner, captor.getValue().getPatient());
        assertEquals("Relative", captor.getValue().getMemberName());
    }

    @Test
    void deleteCannotRemoveAnotherPatientsFamilyRecord() {
        User owner = User.builder().id(12L).email("owner@example.test").build();
        when(users.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(records.findByIdAndPatientId(44L, owner.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(owner.getEmail(), 44L));
        verify(records, never()).delete(any(PatientFamilyRecord.class));
    }
}
