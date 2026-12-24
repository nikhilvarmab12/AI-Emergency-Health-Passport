package com.ehp.backend.emergency.service.impl;

import com.ehp.backend.ai.dto.EmergencyGuidanceResponse;
import com.ehp.backend.emergency.dto.EmergencyAccessLogResponse;
import com.ehp.backend.emergency.dto.EmergencyQrResponse;
import com.ehp.backend.emergency.entity.EmergencyAccessToken;
import com.ehp.backend.emergency.repository.EmergencyAccessTokenRepository;
import com.ehp.backend.emergency.service.EmergencyAccessService;
import com.ehp.backend.emergency.service.EmergencyAccessAttemptAudit;
import com.ehp.backend.emergency.util.EmergencyTokenHasher;
import com.ehp.backend.emergency.util.EmergencyTokenGenerator;
import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.patient.service.PatientHealthRecordFormatter;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ehp.backend.ai.service.EmergencyGuidanceService;
import com.ehp.backend.emergency.entity.EmergencyAccessLog;
import com.ehp.backend.emergency.repository.EmergencyAccessLogRepository;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDateTime;
import java.util.List;


@Service
@RequiredArgsConstructor
public class EmergencyAccessServiceImpl
        implements EmergencyAccessService {

    private final UserRepository userRepository;

    private final EmergencyAccessTokenRepository tokenRepository;

    private final PatientHealthProfileRepository patientHealthProfileRepository;
    private final PatientHealthRecordRepository patientHealthRecordRepository;
    private final EmergencyGuidanceService emergencyGuidanceService;
    private final EmergencyAccessLogRepository emergencyAccessLogRepository;
    private final EmergencyAccessAttemptAudit emergencyAccessAttemptAudit;
    @Value("${app.base-url}")
    private String baseUrl;
    @Override
    @Transactional
    public EmergencyQrResponse generateQrToken(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        PatientHealthProfile profile =
                patientHealthProfileRepository.findByUserId(user.getId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Patient health profile not found"
                                ));

        EmergencyAccessToken accessToken =
                tokenRepository.findByUserId(user.getId())
                        .orElse(null);

        String token = EmergencyTokenGenerator.generateToken();
        String tokenHash = EmergencyTokenHasher.hashToken(token);

        if (accessToken == null) {

            accessToken = EmergencyAccessToken.builder()
                    .user(user)
                    .tokenHash(tokenHash)
                    .active(true)
                    .expiresAt(LocalDateTime.now().plusDays(30))
                    .build();

        } else {

            accessToken.setTokenHash(tokenHash);
            accessToken.setActive(true);
            accessToken.setExpiresAt(LocalDateTime.now().plusDays(30));
        }

        tokenRepository.save(accessToken);

        String accessUrl =
                baseUrl + "/api/v1/emergency/access/" + token;

        return EmergencyQrResponse.builder()
                .message("Emergency QR token generated successfully")
                .accessToken(token)
                .accessUrl(accessUrl)
                .build();
    }

    @Override
    @Transactional
    public void revokeQrToken(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        tokenRepository.findByUserId(user.getId())
                .ifPresent(accessToken -> {

                    accessToken.setActive(false);
                    tokenRepository.save(accessToken);

                    EmergencyAccessLog accessLog =
                            EmergencyAccessLog.builder()
                                    .user(user)
                                    .accessType("QR_REVOKED")
                                    .success(true)
                                    .build();

                    emergencyAccessLogRepository.save(accessLog);
                });
    }
    @Override
    @Transactional
    public EmergencyQrResponse getEmergencyAccess(String token) {

        EmergencyAccessToken accessToken = findValidAccessToken(token);
        User user = accessToken.getUser();

        PatientHealthProfile profile =
                patientHealthProfileRepository
                        .findByUserId(user.getId())
                        .orElseThrow(() ->
                                missingPatientProfile()
                        );

        var healthRecords = patientHealthRecordRepository
                .findByUserIdOrderByCreatedAtDesc(user.getId());

        // SAVE SUCCESSFUL ACCESS LOG
        EmergencyAccessLog accessLog =
                EmergencyAccessLog.builder()
                        .user(user)
                        .accessType("PASSPORT_VIEWED")
                        .success(true)
                        .build();

        emergencyAccessLogRepository.save(accessLog);

        return EmergencyQrResponse.builder()
                .message(
                        "Emergency Health Passport accessed successfully"
                )
                .accessToken(token)
                .accessUrl(
                        baseUrl + "/api/v1/emergency/access/" + token
                )
                .patientId(user.getId())
                .patientName(user.getFullName())
                .bloodGroup(profile.getBloodGroup())
                .bloodGroupSource(bloodGroupSource(profile))
                .allergies(PatientHealthRecordFormatter.append(profile.getAllergies(), healthRecords, "ALLERGY"))
                .chronicDiseases(PatientHealthRecordFormatter.append(profile.getChronicDiseases(), healthRecords, "CONDITION"))
                .currentMedications(
                        PatientHealthRecordFormatter.append(profile.getCurrentMedications(), healthRecords, "MEDICATION")
                )
                .previousSurgeries(
                        PatientHealthRecordFormatter.append(profile.getPreviousSurgeries(), healthRecords, "SURGERY")
                )
                .emergencyContactName(
                        profile.getEmergencyContactName()
                )
                .emergencyContactPhone(
                        profile.getEmergencyContactPhone()
                )
                .emergencyContactRelation(
                        profile.getEmergencyContactRelation()
                )
                .medicalNotes(profile.getMedicalNotes())
                .build();
    }
    @Override
    @Transactional(readOnly = true)
    public EmergencyGuidanceResponse getEmergencyGuidance(
            String token
    ) {

        EmergencyAccessToken accessToken = findValidAccessToken(token);

        User user = accessToken.getUser();

        return emergencyGuidanceService
                .generateEmergencyGuidance(
                        user.getEmail()
                );
    }

    private EmergencyAccessToken findValidAccessToken(String token) {
        LocalDateTime now = LocalDateTime.now();

        return tokenRepository
                .findByTokenHashAndActiveTrueAndExpiresAtAfter(
                        EmergencyTokenHasher.hashToken(token),
                        now
                )
                // Keep existing plaintext QR tokens usable during migration.
                .or(() -> tokenRepository
                        .findByTokenHashAndActiveTrueAndExpiresAtAfter(
                                token,
                                now
                        ))
                .orElseThrow(() -> {
                    emergencyAccessAttemptAudit.recordRejectedTokenAttempt();
                    return new ResponseStatusException(
                            HttpStatus.UNAUTHORIZED,
                            "Invalid or expired emergency access token."
                    );
                });
    }

    private ResourceNotFoundException missingPatientProfile() {
        emergencyAccessAttemptAudit.recordMissingPatientProfile();
        return new ResourceNotFoundException("Patient profile not found.");
    }

    private String bloodGroupSource(PatientHealthProfile profile) {
        if (profile.getBloodGroup() == null || profile.getBloodGroup().isBlank()) {
            return null;
        }
        return profile.getBloodGroupSourceDocumentId() == null
                ? "Patient-entered profile information"
                : "Patient-approved medical document #" + profile.getBloodGroupSourceDocumentId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmergencyAccessLogResponse> getAccessHistory(
            String email
    ) {

        List<EmergencyAccessLog> accessLogs =
                emergencyAccessLogRepository
                        .findByUserEmailOrderByAccessedAtDesc(email);

        return accessLogs.stream()
                .map(log ->
                        EmergencyAccessLogResponse.builder()
                                .id(log.getId())
                                .accessType(log.getAccessType())
                                .success(log.getSuccess())
                                .accessedAt(log.getAccessedAt())
                                .build()
                )
                .toList();
    }
}
