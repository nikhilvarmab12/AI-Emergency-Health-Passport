package com.ehp.backend.patient.service.impl;

import com.ehp.backend.patient.dto.PatientProfileRequest;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.repository.PatientEmergencyContactRepository;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientProfileServiceImplTest {
    @Mock PatientHealthProfileRepository profiles;
    @Mock PatientEmergencyContactRepository contacts;
    @Mock UserRepository users;
    @InjectMocks PatientProfileServiceImpl service;

    @Test
    void updatesOnlyTheAuthenticatedUsersProfileAndAccountDetails() {
        User owner = User.builder().id(20L).email("owner@example.test")
                .fullName("Old Name").phoneNumber("+15550000001").build();
        when(users.findByEmailForUpdate(owner.getEmail())).thenReturn(Optional.of(owner));
        when(profiles.findByUserId(owner.getId())).thenReturn(Optional.empty());
        when(contacts.findByPatientIdOrderByPrimaryContactDescIdAsc(owner.getId())).thenReturn(List.of());
        when(profiles.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.createOrUpdateProfile(owner.getEmail(), PatientProfileRequest.builder()
                .fullName("Updated Name").phoneNumber("+15550000002").bloodGroup("A+").build());

        assertEquals(owner.getId(), response.getUserId());
        assertEquals("Updated Name", response.getFullName());
        assertEquals("+15550000002", response.getPhoneNumber());
        assertEquals("A+", response.getBloodGroup());
        verify(users).save(owner);
    }

    @Test
    void unrelatedProfileEditPreservesBloodGroupDocumentProvenance() {
        User owner = User.builder().id(21L).email("owner2@example.test")
                .fullName("Old Name").phoneNumber("+15550000003").build();
        PatientHealthProfile profile = PatientHealthProfile.builder().id(4L).user(owner)
                .bloodGroup("O+").bloodGroupSourceDocumentId(90L).build();
        when(users.findByEmailForUpdate(owner.getEmail())).thenReturn(Optional.of(owner));
        when(profiles.findByUserId(owner.getId())).thenReturn(Optional.of(profile));
        when(contacts.findByPatientIdOrderByPrimaryContactDescIdAsc(owner.getId())).thenReturn(List.of());
        when(profiles.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.createOrUpdateProfile(owner.getEmail(), PatientProfileRequest.builder()
                .fullName("Updated Name").bloodGroup("O+").build());

        assertEquals(90L, profile.getBloodGroupSourceDocumentId());
    }
}
