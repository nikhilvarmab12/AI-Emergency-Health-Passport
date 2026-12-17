package com.ehp.backend.emergency.service.impl;

import com.ehp.backend.ai.dto.EmergencyGuidanceResponse;
import com.ehp.backend.ai.service.EmergencyGuidanceService;
import com.ehp.backend.emergency.dto.EmergencyQrResponse;
import com.ehp.backend.emergency.entity.EmergencyAccessLog;
import com.ehp.backend.emergency.entity.EmergencyAccessToken;
import com.ehp.backend.emergency.repository.EmergencyAccessLogRepository;
import com.ehp.backend.emergency.repository.EmergencyAccessTokenRepository;
import com.ehp.backend.emergency.service.EmergencyAccessAttemptAudit;
import com.ehp.backend.emergency.util.EmergencyTokenHasher;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmergencyAccessServiceImplTest {

    private static final String EMAIL = "patient@example.com";
    private static final String TOKEN = "sample-emergency-token";
    private static final String BASE_URL = "https://ehp.example.com";

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmergencyAccessTokenRepository tokenRepository;

    @Mock
    private PatientHealthProfileRepository patientHealthProfileRepository;

    @Mock
    private PatientHealthRecordRepository patientHealthRecordRepository;

    @Mock
    private EmergencyGuidanceService emergencyGuidanceService;

    @Mock
    private EmergencyAccessLogRepository emergencyAccessLogRepository;

    @Mock
    private EmergencyAccessAttemptAudit emergencyAccessAttemptAudit;

    @InjectMocks
    private EmergencyAccessServiceImpl service;

    private User user;
    private PatientHealthProfile profile;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "baseUrl", BASE_URL);

        user = User.builder()
                .id(42L)
                .fullName("Alex Patient")
                .email(EMAIL)
                .password("unused-test-value")
                .phoneNumber("5550100")
                .build();

        profile = PatientHealthProfile.builder()
                .id(7L)
                .user(user)
                .bloodGroup("O+")
                .allergies("Peanuts")
                .chronicDiseases("Asthma")
                .currentMedications("Inhaler")
                .previousSurgeries("Appendectomy")
                .emergencyContactName("Jordan Patient")
                .emergencyContactPhone("5550199")
                .emergencyContactRelation("Sibling")
                .medicalNotes("Carry inhaler")
                .build();
    }

    @Test
    void generateQrTokenCreatesAndSavesActiveTokenWithThirtyDayExpiry() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(patientHealthProfileRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(profile));
        when(tokenRepository.findByUserId(user.getId()))
                .thenReturn(Optional.empty());

        LocalDateTime beforeGeneration = LocalDateTime.now();
        EmergencyQrResponse response = service.generateQrToken(EMAIL);
        LocalDateTime afterGeneration = LocalDateTime.now();

        ArgumentCaptor<EmergencyAccessToken> tokenCaptor =
                ArgumentCaptor.forClass(EmergencyAccessToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        EmergencyAccessToken savedToken = tokenCaptor.getValue();

        assertTrue(savedToken.getActive());
        assertSame(user, savedToken.getUser());
        assertEquals(EmergencyTokenHasher.hashToken(response.getAccessToken()),
                savedToken.getTokenHash());
        assertFalse(response.getAccessToken().equals(savedToken.getTokenHash()));
        assertTrue(savedToken.getExpiresAt().isAfter(
                beforeGeneration.plusDays(30).minusSeconds(1)));
        assertTrue(savedToken.getExpiresAt().isBefore(
                afterGeneration.plusDays(30).plusSeconds(1)));
        assertEquals("Emergency QR token generated successfully",
                response.getMessage());
        assertEquals(BASE_URL + "/api/v1/emergency/access/"
                + response.getAccessToken(), response.getAccessUrl());
    }

    @Test
    void generateQrTokenReplacesAndReactivatesExistingToken() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(patientHealthProfileRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(profile));
        EmergencyAccessToken existingToken = EmergencyAccessToken.builder()
                .id(9L)
                .user(user)
                .tokenHash(EmergencyTokenHasher.hashToken("old-token"))
                .active(false)
                .expiresAt(LocalDateTime.now().minusDays(1))
                .build();
        when(tokenRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(existingToken));

        EmergencyQrResponse response = service.generateQrToken(EMAIL);

        verify(tokenRepository).save(existingToken);
        assertTrue(existingToken.getActive());
        assertEquals(EmergencyTokenHasher.hashToken(response.getAccessToken()),
                existingToken.getTokenHash());
        assertFalse(EmergencyTokenHasher.hashToken(response.getAccessToken())
                .equals(EmergencyTokenHasher.hashToken("old-token")));
        assertTrue(existingToken.getExpiresAt().isAfter(LocalDateTime.now()));
    }

    @Test
    void revokeQrTokenDeactivatesTokenAndRecordsQrRevokedEvent() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        EmergencyAccessToken existingToken = EmergencyAccessToken.builder()
                .id(9L)
                .user(user)
                .tokenHash(EmergencyTokenHasher.hashToken(TOKEN))
                .active(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(tokenRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(existingToken));

        service.revokeQrToken(EMAIL);

        assertFalse(existingToken.getActive());
        verify(tokenRepository).save(existingToken);
        ArgumentCaptor<EmergencyAccessLog> logCaptor =
                ArgumentCaptor.forClass(EmergencyAccessLog.class);
        verify(emergencyAccessLogRepository).save(logCaptor.capture());
        EmergencyAccessLog log = logCaptor.getValue();
        assertSame(user, log.getUser());
        assertEquals("QR_REVOKED", log.getAccessType());
        assertTrue(log.getSuccess());
    }

    @Test
    void revokeQrTokenWithoutExistingTokenDoesNotSaveTokenOrLog() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(tokenRepository.findByUserId(user.getId()))
                .thenReturn(Optional.empty());

        service.revokeQrToken(EMAIL);

        verify(tokenRepository, never()).save(any(EmergencyAccessToken.class));
        verify(emergencyAccessLogRepository, never())
                .save(any(EmergencyAccessLog.class));
    }

    @Test
    void getEmergencyAccessReturnsPatientProfileAndRecordsSuccessfulEvent() {
        EmergencyAccessToken accessToken = EmergencyAccessToken.builder()
                .id(9L)
                .user(user)
                .tokenHash(EmergencyTokenHasher.hashToken(TOKEN))
                .active(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class)))
                .thenReturn(Optional.of(accessToken));
        when(patientHealthProfileRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(profile));
        when(patientHealthRecordRepository.findByUserIdOrderByCreatedAtDesc(user.getId()))
                .thenReturn(java.util.List.of());

        LocalDateTime beforeValidation = LocalDateTime.now();
        EmergencyQrResponse response = service.getEmergencyAccess(TOKEN);
        LocalDateTime afterValidation = LocalDateTime.now();

        ArgumentCaptor<LocalDateTime> nowCaptor =
                ArgumentCaptor.forClass(LocalDateTime.class);
        verify(tokenRepository).findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)), nowCaptor.capture());
        assertTrue(!nowCaptor.getValue().isBefore(beforeValidation));
        assertTrue(!nowCaptor.getValue().isAfter(afterValidation));

        assertEquals(user.getId(), response.getPatientId());
        assertEquals(user.getFullName(), response.getPatientName());
        assertEquals(profile.getBloodGroup(), response.getBloodGroup());
        assertTrue(response.getAllergies().contains("Patient-entered profile information:\n"
                + profile.getAllergies()));
        assertTrue(response.getChronicDiseases().contains(
                "Patient-entered profile information:\n" + profile.getChronicDiseases()));
        assertTrue(response.getCurrentMedications().contains(
                "Patient-entered profile information:\n" + profile.getCurrentMedications()));
        assertTrue(response.getPreviousSurgeries().contains(
                "Patient-entered profile information:\n" + profile.getPreviousSurgeries()));
        assertEquals(profile.getEmergencyContactName(),
                response.getEmergencyContactName());
        assertEquals(profile.getEmergencyContactPhone(),
                response.getEmergencyContactPhone());
        assertEquals(profile.getEmergencyContactRelation(),
                response.getEmergencyContactRelation());
        assertEquals(profile.getMedicalNotes(), response.getMedicalNotes());

        ArgumentCaptor<EmergencyAccessLog> logCaptor =
                ArgumentCaptor.forClass(EmergencyAccessLog.class);
        verify(emergencyAccessLogRepository).save(logCaptor.capture());
        EmergencyAccessLog log = logCaptor.getValue();
        assertSame(user, log.getUser());
        assertEquals("PASSPORT_VIEWED", log.getAccessType());
        assertTrue(log.getSuccess());
        assertNull(log.getToken());
        assertEquals(TOKEN, response.getAccessToken());
        assertFalse(EmergencyTokenHasher.hashToken(TOKEN)
                .equals(response.getAccessToken()));
    }

    @Test
    void getEmergencyAccessRejectsInvalidOrExpiredTokenWithoutSuccessLog() {
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class)))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getEmergencyAccess(TOKEN)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(tokenRepository).findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class));
        verify(tokenRepository).findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(TOKEN), any(LocalDateTime.class));
        verify(emergencyAccessLogRepository, never())
                .save(any(EmergencyAccessLog.class));
        verifyNoInteractions(patientHealthProfileRepository);
        verify(emergencyAccessAttemptAudit).recordRejectedTokenAttempt();
    }

    @Test
    void getEmergencyAccessSupportsExistingPlaintextTokenRows() {
        EmergencyAccessToken legacyToken = EmergencyAccessToken.builder()
                .id(9L)
                .user(user)
                .tokenHash(TOKEN)
                .active(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class)))
                .thenReturn(Optional.empty());
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(TOKEN), any(LocalDateTime.class)))
                .thenReturn(Optional.of(legacyToken));
        when(patientHealthProfileRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(profile));

        EmergencyQrResponse response = service.getEmergencyAccess(TOKEN);

        assertEquals(TOKEN, response.getAccessToken());
        verify(tokenRepository).findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class));
        verify(tokenRepository).findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(TOKEN), any(LocalDateTime.class));
    }

    @Test
    void getEmergencyAccessWithMissingProfileThrowsAndDoesNotLogSuccess() {
        EmergencyAccessToken accessToken = EmergencyAccessToken.builder()
                .id(9L)
                .user(user)
                .tokenHash(EmergencyTokenHasher.hashToken(TOKEN))
                .active(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class)))
                .thenReturn(Optional.of(accessToken));
        when(patientHealthProfileRepository.findByUserId(user.getId()))
                .thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> service.getEmergencyAccess(TOKEN)
        );

        assertEquals("Patient profile not found.", exception.getMessage());
        verify(emergencyAccessAttemptAudit).recordMissingPatientProfile();
        verify(emergencyAccessLogRepository, never())
                .save(any(EmergencyAccessLog.class));
    }

    @Test
    void getEmergencyAccessIncludesSourcedDeduplicatedStructuredHealthHistory() {
        EmergencyAccessToken accessToken = EmergencyAccessToken.builder()
                .id(9L).user(user).tokenHash(EmergencyTokenHasher.hashToken(TOKEN))
                .active(true).expiresAt(LocalDateTime.now().plusDays(1)).build();
        PatientHealthRecord profileDuplicate = PatientHealthRecord.builder()
                .id(32L).user(user).category("ALLERGY").name(" peanuts ")
                .source("PATIENT_ENTERED").build();
        PatientHealthRecord allergy = PatientHealthRecord.builder()
                .id(33L).user(user).category("ALLERGY").name("Penicillin")
                .severity("Severe").description("Hives").source("PATIENT_ENTERED")
                .eventDate(java.time.LocalDate.of(2024, 1, 2)).build();
        PatientHealthRecord documentApproved = PatientHealthRecord.builder()
                .id(34L).user(user).category("ALLERGY").name("Latex")
                .source("DOCUMENT_APPROVED").sourceDocumentId(88L).build();
        PatientHealthRecord pending = PatientHealthRecord.builder()
                .id(35L).user(user).category("ALLERGY").name("Pending allergy")
                .source("DOCUMENT_PENDING").sourceDocumentId(89L).build();
        PatientHealthRecord rejected = PatientHealthRecord.builder()
                .id(36L).user(user).category("ALLERGY").name("Rejected allergy")
                .source("DOCUMENT_REJECTED").sourceDocumentId(90L).build();
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)), any(LocalDateTime.class)))
                .thenReturn(Optional.of(accessToken));
        when(patientHealthProfileRepository.findByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(patientHealthRecordRepository.findByUserIdOrderByCreatedAtDesc(user.getId()))
                .thenReturn(java.util.List.of(
                        profileDuplicate, allergy, documentApproved, pending, rejected));

        EmergencyQrResponse response = service.getEmergencyAccess(TOKEN);

        assertTrue(response.getAllergies().contains("Peanuts"));
        assertTrue(response.getAllergies().contains("Penicillin"));
        assertTrue(response.getAllergies().contains("Source: Patient-entered information"));
        assertTrue(response.getAllergies().contains(
                "Document-approved information, unchanged; source document #88"));
        assertTrue(response.getAllergies().contains("Event date 2024-01-02"));
        assertTrue(response.getAllergies().contains("Patient-entered profile information:"));
        assertEquals(1, response.getAllergies().split("Peanuts", -1).length - 1);
        assertFalse(response.getAllergies().contains("Pending allergy"));
        assertFalse(response.getAllergies().contains("Rejected allergy"));
        assertEquals("Patient-entered profile information", response.getBloodGroupSource());
        verify(patientHealthRecordRepository).findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    @Test
    void getEmergencyAccessPreservesApprovedBloodGroupSourceReference() {
        profile.setBloodGroupSourceDocumentId(177L);
        EmergencyAccessToken accessToken = EmergencyAccessToken.builder()
                .id(9L).user(user).tokenHash(EmergencyTokenHasher.hashToken(TOKEN))
                .active(true).expiresAt(LocalDateTime.now().plusDays(1)).build();
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)), any(LocalDateTime.class)))
                .thenReturn(Optional.of(accessToken));
        when(patientHealthProfileRepository.findByUserId(user.getId()))
                .thenReturn(Optional.of(profile));
        when(patientHealthRecordRepository.findByUserIdOrderByCreatedAtDesc(user.getId()))
                .thenReturn(java.util.List.of());

        EmergencyQrResponse response = service.getEmergencyAccess(TOKEN);

        assertEquals("O+", response.getBloodGroup());
        assertEquals("Patient-approved medical document #177", response.getBloodGroupSource());
        verify(patientHealthRecordRepository).findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    @Test
    void getEmergencyGuidanceAcceptsValidTokenAndDelegatesByEmail() {
        EmergencyAccessToken accessToken = EmergencyAccessToken.builder()
                .id(9L)
                .user(user)
                .tokenHash(EmergencyTokenHasher.hashToken(TOKEN))
                .active(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        EmergencyGuidanceResponse guidance = EmergencyGuidanceResponse
                .builder()
                .patientName(user.getFullName())
                .overallGuidance("Seek emergency care")
                .build();
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class)))
                .thenReturn(Optional.of(accessToken));
        when(emergencyGuidanceService.generateEmergencyGuidance(EMAIL))
                .thenReturn(guidance);

        EmergencyGuidanceResponse response =
                service.getEmergencyGuidance(TOKEN);

        assertSame(guidance, response);
        verify(tokenRepository).findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class));
        verify(emergencyGuidanceService).generateEmergencyGuidance(EMAIL);
    }

    @Test
    void getEmergencyGuidanceRejectsInvalidOrExpiredToken() {
        when(tokenRepository.findByTokenHashAndActiveTrueAndExpiresAtAfter(
                eq(EmergencyTokenHasher.hashToken(TOKEN)),
                any(LocalDateTime.class)))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getEmergencyGuidance(TOKEN)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(emergencyGuidanceService, never())
                .generateEmergencyGuidance(any());
    }
}
