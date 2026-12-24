package com.ehp.backend.emergency.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.emergency.dto.EmergencyPassportResponse;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.patient.service.PatientHealthRecordFormatter;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import com.ehp.backend.emergency.service.EmergencyPassportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmergencyPassportServiceImpl
        implements EmergencyPassportService {

    private final UserRepository userRepository;
    private final PatientHealthProfileRepository profileRepository;
    private final PatientHealthRecordRepository healthRecordRepository;

    @Override
    @Transactional(readOnly = true)
    public EmergencyPassportResponse getEmergencyPassport(
            String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        PatientHealthProfile profile =
                profileRepository.findByUserId(user.getId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Patient health profile not found"
                                ));

        var records = healthRecordRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        return EmergencyPassportResponse.builder()
                .patientId(user.getId())
                .patientName(user.getFullName())
                .bloodGroup(profile.getBloodGroup())
                .bloodGroupSource(bloodGroupSource(profile))
                .allergies(PatientHealthRecordFormatter.append(profile.getAllergies(), records, "ALLERGY"))
                .chronicDiseases(PatientHealthRecordFormatter.append(profile.getChronicDiseases(), records, "CONDITION"))
                .currentMedications(
                        PatientHealthRecordFormatter.append(profile.getCurrentMedications(), records, "MEDICATION")
                )
                .previousSurgeries(
                        PatientHealthRecordFormatter.append(profile.getPreviousSurgeries(), records, "SURGERY")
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

    private String bloodGroupSource(PatientHealthProfile profile) {
        if (profile.getBloodGroup() == null || profile.getBloodGroup().isBlank()) {
            return null;
        }
        return profile.getBloodGroupSourceDocumentId() == null
                ? "Patient-entered profile information"
                : "Patient-approved medical document #" + profile.getBloodGroupSourceDocumentId();
    }
}
