package com.ehp.backend.ai.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.ai.dto.AiHealthSummaryResponse;
import com.ehp.backend.ai.service.AiHealthSummaryService;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiHealthSummaryServiceImpl
        implements AiHealthSummaryService {

    private final UserRepository userRepository;
    private final PatientHealthProfileRepository profileRepository;
    private final PatientHealthRecordRepository healthRecordRepository;

    @Override
    @Transactional(readOnly = true)
    public AiHealthSummaryResponse generateHealthSummary(
            String email
    ) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        PatientHealthProfile profile =
                profileRepository.findByUserId(user.getId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Patient profile not found. " +
                                                "Please complete your health profile first."
                                )
                        );

        List<PatientHealthRecord> records =
                healthRecordRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        EmergencyHealthInformation.CategoryInformation allergies =
                EmergencyHealthInformation.forCategory(
                        "ALLERGY", profile.getAllergies(), records);
        EmergencyHealthInformation.CategoryInformation conditions =
                EmergencyHealthInformation.forCategory(
                        "CONDITION", profile.getChronicDiseases(), records);
        EmergencyHealthInformation.CategoryInformation medications =
                EmergencyHealthInformation.forCategory(
                        "MEDICATION", profile.getCurrentMedications(), records);
        EmergencyHealthInformation.CategoryInformation surgeries =
                EmergencyHealthInformation.forCategory(
                        "SURGERY", profile.getPreviousSurgeries(), records);

        List<String> importantInformation = new ArrayList<>();
        List<String> medicalConditions = new ArrayList<>();
        List<String> currentMedications = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();

        if (!allergies.entries().isEmpty()) {
            allergies.entries().forEach(entry ->
                    importantInformation.add("Recorded allergy: " + entry.withProvenance()));
            recommendations.add(
                    "Verify recorded allergy information with the patient or source."
            );
        } else if (allergies.canReportNoKnownAllergies()) {
            importantInformation.add(
                    "Patient reports no known allergies. Source: "
                            + String.join("; ", allergies.noneKnownSources())
            );
        } else if (allergies.hasUnknownStatements()) {
            importantInformation.add("Allergy status is unknown or not documented; absence is not confirmed. Source: "
                    + allergies.unknownStatementsWithProvenance());
        } else if (allergies.hasUncertainStatements()) {
            importantInformation.add("Unconfirmed allergy statement: "
                    + allergies.uncertainStatementsWithProvenance());
            recommendations.add(
                    "Verify the unconfirmed allergy statement with the patient or source."
            );
        } else {
            importantInformation.add(
                    "Allergy information is not documented; absence is not confirmed."
            );
        }

        if (allergies.hasConflictingNoneKnownStatement()) {
            importantInformation.add(
                    "A no-known-allergies statement and recorded allergies both exist; verify the conflicting information."
            );
        }
        if (allergies.hasConflictingUnknownStatement()) {
            importantInformation.add(
                    "A no-known-allergies statement conflicts with an unknown or unconfirmed allergy statement; verify the information."
            );
        }
        if (allergies.hasSubstanceSpecificNegativeStatements()) {
            importantInformation.add(
                    "Substance-specific negative allergy statement (does not establish overall allergy status): "
                            + allergies.substanceSpecificNegativeStatementsWithProvenance());
            recommendations.add(
                    "Verify substance-specific negative allergy statements with the patient or source."
            );
        }
        if (!allergies.entries().isEmpty() && allergies.hasUnknownStatements()) {
            importantInformation.add("Allergy status also includes an unknown or not documented statement: "
                    + allergies.unknownStatementsWithProvenance());
        }
        if (!allergies.entries().isEmpty() && allergies.hasUncertainStatements()) {
            importantInformation.add("An unconfirmed allergy statement also exists: "
                    + allergies.uncertainStatementsWithProvenance());
        }

        conditions.entries().forEach(entry ->
                medicalConditions.add(entry.withProvenance()));
        if (!conditions.entries().isEmpty()) {
            recommendations.add(
                    "Review recorded condition information and independently verify it."
            );
        }

        medications.entries().forEach(entry ->
                currentMedications.add(entry.withProvenance()));
        if (!medications.entries().isEmpty()) {
            recommendations.add(
                    "Review recorded medication information and independently verify it."
            );
        }

        if (EmergencyHealthInformation.hasKnownBloodGroup(profile.getBloodGroup())) {
            importantInformation.add("Blood group: " + profile.getBloodGroup()
                    + " — Source: " + bloodGroupSource(profile));
        } else {
            recommendations.add(EmergencyHealthInformation.bloodGroupInformationGap(
                    profile.getBloodGroup()));
        }

        if (EmergencyHealthInformation.hasMeaningfulValue(
                profile.getEmergencyContactName()
        )) {

            recommendations.add(
                    "Emergency contact available: " +
                            profile.getEmergencyContactName()
            );
        } else {
            recommendations.add("Emergency contact information is not provided.");
        }

        surgeries.entries().forEach(entry ->
                medicalConditions.add("Previous surgery: " + entry.withProvenance()));

        if (EmergencyHealthInformation.hasMeaningfulValue(
                profile.getMedicalNotes()
        )) {

            recommendations.add(
                    "Review additional medical notes and their source."
            );
        }

        if (medicalConditions.isEmpty()) {
            medicalConditions.add(
                    "Condition and surgery history is not documented."
            );
        }

        if (currentMedications.isEmpty()) {
            currentMedications.add("Medication information is not documented.");
        }

        if (recommendations.isEmpty()) {
            recommendations.add(
                    "Review the available health information and verify it independently."
            );
        }

        String summary =
                generateSummary(
                        user,
                        profile,
                        allergies,
                        conditions,
                        medications,
                        surgeries
                );

        return AiHealthSummaryResponse.builder()
                .patientName(user.getFullName())
                .bloodGroup(EmergencyHealthInformation.bloodGroupDisplayValue(
                        profile.getBloodGroup()))
                .emergencyPriority(null)
                .summary(summary)
                .criticalAlerts(importantInformation)
                .medicalConditions(medicalConditions)
                .currentMedications(currentMedications)
                .emergencyRecommendations(recommendations)
                .disclaimer(
                        "This automated, rule-based output organizes available patient-entered and patient-approved records. It is not a clinical assessment, diagnosis, triage decision, or treatment recommendation. Healthcare professionals must independently verify all information.")
                .build();
    }

    private String generateSummary(
            User user,
            PatientHealthProfile profile,
            EmergencyHealthInformation.CategoryInformation allergies,
            EmergencyHealthInformation.CategoryInformation conditions,
            EmergencyHealthInformation.CategoryInformation medications,
            EmergencyHealthInformation.CategoryInformation surgeries
    ) {

        StringBuilder summary =
                new StringBuilder();

        summary.append(user.getFullName())
                .append("'s available health information is organized below from recorded profile and structured sources. ");

        if (EmergencyHealthInformation.hasKnownBloodGroup(profile.getBloodGroup())) {
            summary.append(
                    "Documented blood group is "
            ).append(
                    profile.getBloodGroup()
            ).append(
                    ". "
            );
        } else if (EmergencyHealthInformation.isUnknownBloodGroup(profile.getBloodGroup())) {
            summary.append("Blood group is marked unknown and is not recorded. ");
        }

        if (!allergies.entries().isEmpty()) {
            summary.append(
                    "Recorded allergy information: "
            ).append(
                    allergies.entries().stream()
                            .map(EmergencyHealthInformation.Entry::withProvenance)
                            .collect(Collectors.joining(", "))
            ).append(
                    ". "
            );
        } else if (allergies.canReportNoKnownAllergies()) {
            summary.append("The patient reports no known allergies. ");
        } else if (allergies.hasUnknownStatements()) {
            summary.append("Allergy status is unknown or not documented; absence is not confirmed. ");
        } else if (allergies.hasUncertainStatements()) {
            summary.append("An unconfirmed allergy statement requires review. ");
        } else {
            summary.append("Allergy information has not been provided. ");
        }
        if (allergies.hasSubstanceSpecificNegativeStatements()) {
            summary.append("A substance-specific negative allergy statement does not establish overall allergy status: ")
                    .append(allergies.substanceSpecificNegativeStatementsWithProvenance())
                    .append(". ");
        }

        if (!conditions.entries().isEmpty()) {
            summary.append(
                    "Recorded condition(s): "
            ).append(
                    conditions.entries().stream()
                            .map(EmergencyHealthInformation.Entry::withProvenance)
                            .collect(Collectors.joining(", "))
            ).append(
                    ". "
            );
        }

        if (!medications.entries().isEmpty()) {
            summary.append(
                    "Recorded medication(s): "
            ).append(
                    medications.entries().stream()
                            .map(EmergencyHealthInformation.Entry::withProvenance)
                            .collect(Collectors.joining(", "))
            ).append(
                    ". "
            );
        }

        if (!surgeries.entries().isEmpty()) {
            summary.append("Recorded surgery history: ")
                    .append(surgeries.entries().stream()
                            .map(EmergencyHealthInformation.Entry::withProvenance)
                            .collect(Collectors.joining(", ")))
                    .append(". ");
        }

        summary.append(
                "Information may be incomplete and should be independently verified by healthcare professionals."
        );

        return summary.toString();
    }

    private String bloodGroupSource(PatientHealthProfile profile) {
        return profile.getBloodGroupSourceDocumentId() == null
                ? "Health profile"
                : "Health profile; patient-approved document #"
                        + profile.getBloodGroupSourceDocumentId();
    }
}
