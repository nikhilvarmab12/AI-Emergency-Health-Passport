package com.ehp.backend.ai.service.impl;

import com.ehp.backend.ai.dto.AiEmergencyRiskResponse;
import com.ehp.backend.ai.service.AiEmergencyRiskService;
import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AiEmergencyRiskServiceImpl
        implements AiEmergencyRiskService {

    private final UserRepository userRepository;
    private final PatientHealthProfileRepository profileRepository;
    private final PatientHealthRecordRepository healthRecordRepository;

    @Override
    @Transactional(readOnly = true)
    public AiEmergencyRiskResponse generateEmergencyRiskAnalysis(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        PatientHealthProfile profile = profileRepository.findByUserId(user.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient health profile not found"));

        List<PatientHealthRecord> records =
                healthRecordRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        EmergencyHealthInformation.CategoryInformation allergies =
                EmergencyHealthInformation.forCategory("ALLERGY", profile.getAllergies(), records);
        EmergencyHealthInformation.CategoryInformation conditions =
                EmergencyHealthInformation.forCategory("CONDITION", profile.getChronicDiseases(), records);
        EmergencyHealthInformation.CategoryInformation medications =
                EmergencyHealthInformation.forCategory("MEDICATION", profile.getCurrentMedications(), records);
        EmergencyHealthInformation.CategoryInformation surgeries =
                EmergencyHealthInformation.forCategory("SURGERY", profile.getPreviousSurgeries(), records);

        List<String> recordedInformation = new ArrayList<>();
        List<String> informationGaps = new ArrayList<>();
        List<String> recommendedActions = new ArrayList<>();

        allergies.entries().forEach(entry ->
                recordedInformation.add("Recorded allergy: " + entry.withProvenance()));
        if (allergies.entries().isEmpty()) {
            if (allergies.canReportNoKnownAllergies()) {
                recordedInformation.add("Patient reports no known allergies. Source: "
                        + String.join("; ", allergies.noneKnownSources()));
            } else if (allergies.hasUnknownStatements()) {
                informationGaps.add("Allergy status is unknown or not documented; absence is not confirmed. Source: "
                        + allergies.unknownStatementsWithProvenance());
            } else if (allergies.hasUncertainStatements()) {
                informationGaps.add("Unconfirmed allergy statement: "
                        + allergies.uncertainStatementsWithProvenance());
            } else {
                informationGaps.add(
                        "Allergy information is not documented; absence is not confirmed.");
            }
        } else {
            if (allergies.hasUnknownStatements()) {
                informationGaps.add("Allergy status also includes an unknown or not documented statement: "
                        + allergies.unknownStatementsWithProvenance());
            }
            if (allergies.hasUncertainStatements()) {
                informationGaps.add("An unconfirmed allergy statement also exists: "
                        + allergies.uncertainStatementsWithProvenance());
            }
        }
        if (allergies.hasConflictingNoneKnownStatement()) {
            informationGaps.add(
                    "A no-known-allergies statement and recorded allergies both exist; verify the conflicting information.");
        }
        if (allergies.hasConflictingUnknownStatement()) {
            informationGaps.add(
                    "A no-known-allergies statement conflicts with an unknown or unconfirmed allergy statement; verify the information.");
        }
        if (allergies.hasSubstanceSpecificNegativeStatements()) {
            informationGaps.add(
                    "A substance-specific negative allergy statement does not establish overall allergy status: "
                            + allergies.substanceSpecificNegativeStatementsWithProvenance());
        }

        conditions.entries().forEach(entry ->
                recordedInformation.add("Recorded condition: " + entry.withProvenance()));
        medications.entries().forEach(entry ->
                recordedInformation.add("Recorded medication: " + entry.withProvenance()));
        surgeries.entries().forEach(entry ->
                recordedInformation.add("Recorded surgery: " + entry.withProvenance()));

        if (EmergencyHealthInformation.hasKnownBloodGroup(profile.getBloodGroup())) {
            recordedInformation.add("Blood group: " + profile.getBloodGroup()
                    + " — Source: " + bloodGroupSource(profile));
        } else {
            informationGaps.add(EmergencyHealthInformation.bloodGroupInformationGap(
                    profile.getBloodGroup()));
        }

        if (!EmergencyHealthInformation.hasMeaningfulValue(
                profile.getEmergencyContactPhone())) {
            informationGaps.add("Emergency contact phone number is not provided.");
        }
        if (conditions.entries().isEmpty()) {
            informationGaps.add("Condition history is not documented.");
        }
        if (medications.entries().isEmpty()) {
            informationGaps.add("Medication information is not documented.");
        }
        if (surgeries.entries().isEmpty()) {
            informationGaps.add("Surgery history is not documented.");
        }

        if (!recordedInformation.isEmpty()) {
            recommendedActions.add(
                    "Review the recorded information and verify it with the patient or source.");
        }
        if (!informationGaps.isEmpty()) {
            recommendedActions.add(
                    "Ask the patient or caregiver for missing information when feasible.");
        }
        recommendedActions.add(
                "Independently verify all patient information with the patient or source.");

        if (recordedInformation.isEmpty()) {
            recordedInformation.add(
                    "No supported health information is documented; this does not confirm its absence.");
        }

        return AiEmergencyRiskResponse.builder()
                .patientName(user.getFullName())
                .criticalFactors(recordedInformation)
                .informationGaps(informationGaps)
                .aiAssessment(
                        "This automated, rule-based review organizes available health information and missing details. It does not calculate or imply a clinical risk assessment or triage level.")
                .recommendedActions(recommendedActions)
                .disclaimer(
                        "This automated, rule-based output is not a clinical assessment, diagnosis, triage decision, or treatment recommendation. Information may be incomplete and must be independently verified by healthcare professionals.")
                .build();
    }

    private String bloodGroupSource(PatientHealthProfile profile) {
        return profile.getBloodGroupSourceDocumentId() == null
                ? "Health profile"
                : "Health profile; patient-approved document #"
                        + profile.getBloodGroupSourceDocumentId();
    }
}
