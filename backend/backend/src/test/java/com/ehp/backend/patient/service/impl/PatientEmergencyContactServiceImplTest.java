package com.ehp.backend.patient.service.impl;

import com.ehp.backend.common.exception.PhoneNumberAlreadyExistsException;
import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.dto.PatientEmergencyContactRequest;
import com.ehp.backend.patient.entity.PatientEmergencyContact;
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
class PatientEmergencyContactServiceImplTest {
    @Mock PatientEmergencyContactRepository contacts;
    @Mock PatientHealthProfileRepository profiles;
    @Mock UserRepository users;
    @InjectMocks PatientEmergencyContactServiceImpl service;

    @Test
    void firstContactBecomesPrimaryAndIsOwnedByAuthenticatedPatient() {
        User owner = User.builder().id(14L).email("owner@example.test").build();
        when(users.findByEmailForUpdate(owner.getEmail())).thenReturn(Optional.of(owner));
        when(contacts.existsByPatientIdAndPhoneNumber(owner.getId(), "+15550123")).thenReturn(false);
        when(contacts.findByPatientIdOrderByPrimaryContactDescIdAsc(owner.getId())).thenReturn(List.of());
        when(contacts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PatientHealthProfile profile = PatientHealthProfile.builder().user(owner).build();
        when(profiles.findByUserId(owner.getId())).thenReturn(Optional.of(profile));

        service.create(owner.getEmail(), PatientEmergencyContactRequest.builder()
                .contactName("Emergency Contact").relationship("Friend")
                .phoneNumber("+15550123").build());

        var captor = org.mockito.ArgumentCaptor.forClass(PatientEmergencyContact.class);
        verify(contacts).save(captor.capture());
        assertSame(owner, captor.getValue().getPatient());
        assertTrue(captor.getValue().isPrimaryContact());
        assertEquals("Emergency Contact", profile.getEmergencyContactName());
        assertEquals("+15550123", profile.getEmergencyContactPhone());
        assertEquals("Friend", profile.getEmergencyContactRelation());
        verify(profiles).save(profile);
    }

    @Test
    void duplicateContactPhoneIsRejected() {
        User owner = User.builder().id(14L).email("owner@example.test").build();
        when(users.findByEmailForUpdate(owner.getEmail())).thenReturn(Optional.of(owner));
        when(contacts.existsByPatientIdAndPhoneNumber(owner.getId(), "+15550123")).thenReturn(true);

        assertThrows(PhoneNumberAlreadyExistsException.class, () -> service.create(owner.getEmail(),
                PatientEmergencyContactRequest.builder().contactName("Contact").relationship("Friend")
                        .phoneNumber("+15550123").build()));
        verify(contacts, never()).save(any());
    }

    @Test
    void updateCannotAccessAnotherPatientsContact() {
        User owner = User.builder().id(14L).email("owner@example.test").build();
        when(users.findByEmailForUpdate(owner.getEmail())).thenReturn(Optional.of(owner));
        when(contacts.findByIdAndPatientId(55L, owner.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.update(owner.getEmail(), 55L,
                PatientEmergencyContactRequest.builder().contactName("Contact").relationship("Friend")
                        .phoneNumber("+15550123").build()));
        verify(contacts, never()).save(any());
    }
}
