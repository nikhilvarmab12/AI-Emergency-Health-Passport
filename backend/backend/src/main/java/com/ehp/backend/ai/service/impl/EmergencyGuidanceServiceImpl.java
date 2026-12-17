package com.ehp.backend.ai.service.impl;

import com.ehp.backend.ai.dto.EmergencyGuidanceResponse;
import com.ehp.backend.ai.service.EmergencyGuidanceService;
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
public class EmergencyGuidanceServiceImpl
        implements EmergencyGuidanceService {

    private final UserRepository userRepository;
    private final PatientHealthProfileRepository profileRepository;
    private final PatientHealthRecordRepository healthRecordRepository;

    @Override
    @Transactional(readOnly = true)
    public EmergencyGuidanceResponse generateEmergencyGuidance(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        PatientHealthProfile profile = profileRepository.findByUserId(user.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient profile not found"));

        List<PatientHealthRecord> records =
                healthRecordRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        EmergencyHealthInformation.CategoryInformation allergies =
                EmergencyHealthInformation.forCategory("ALLERGY", profile.getAllergies(), records);
        EmergencyHealthInformation.CategoryInformation conditions =
                EmergencyHealthInformation.forCategory(
                        "CONDITION", profile.getChronicDiseases(), records);
        EmergencyHealthInformation.CategoryInformation medications =
                EmergencyHealthInformation.forCategory(
                        "MEDICATION", profile.getCurrentMedications(), records);
        EmergencyHealthInformation.CategoryInformation surgeries =
                EmergencyHealthInformation.forCategory(
                        "SURGERY", profile.getPreviousSurgeries(), records);

        List<String> immediateInformationChecks = new ArrayList<>();
        List<String> allergyInformation = new ArrayList<>();
        List<String> conditionConsiderations = new ArrayList<>();
        List<String> medicationWarnings = new ArrayList<>();
        List<String> bloodGroupPrecautions = new ArrayList<>();
        List<String> priorityActions = new ArrayList<>();

        allergies.entries().forEach(entry ->
                allergyInformation.add("Recorded allergy: " + entry.withProvenance()));
        if (allergies.entries().isEmpty()) {
            if (allergies.canReportNoKnownAllergies()) {
                allergyInformation.add("Patient reports no known allergies. Source: "
                        + String.join("; ", allergies.noneKnownSources())
                        + ". This is a patient-reported statement, not an independently verified absence.");
            } else if (allergies.hasUnknownStatements()) {
                allergyInformation.add("Allergy status is unknown or not documented; absence is not confirmed. Source: "
                        + allergies.unknownStatementsWithProvenance());
            } else if (allergies.hasUncertainStatements()) {
                allergyInformation.add("Unconfirmed allergy statement: "
                        + allergies.uncertainStatementsWithProvenance());
            } else {
                allergyInformation.add(
                        "Allergy information is not documented; absence is not confirmed.");
            }
        } else {
            if (allergies.hasUnknownStatements()) {
                allergyInformation.add("Allergy status also includes an unknown or not documented statement: "
                        + allergies.unknownStatementsWithProvenance());
            }
            if (allergies.hasUncertainStatements()) {
                allergyInformation.add("An unconfirmed allergy statement also exists: "
                        + allergies.uncertainStatementsWithProvenance());
            }
        }
        if (allergies.hasConflictingNoneKnownStatement()) {
            allergyInformation.add(
                    "A no-known-allergies statement and recorded allergies both exist; verify the conflicting information.");
        }
        if (allergies.hasConflictingUnknownStatement()) {
            allergyInformation.add(
                    "A no-known-allergies statement conflicts with an unknown or unconfirmed allergy statement; verify the information.");
        }
        if (allergies.hasSubstanceSpecificNegativeStatements()) {
            allergyInformation.add(
                    "Substance-specific negative allergy statement (does not establish overall allergy status): "
                            + allergies.substanceSpecificNegativeStatementsWithProvenance());
            immediateInformationChecks.add(
                    "Verify substance-specific negative allergy statements with the patient or source.");
        }
        if (!allergies.entries().isEmpty() || allergies.hasUncertainStatements()) {
            immediateInformationChecks.add(
                    "Verify recorded or unconfirmed allergy information with the patient or source.");
        }

        conditions.entries().forEach(entry ->
                conditionConsiderations.add("Recorded condition: " + entry.withProvenance()));
        if (!conditions.entries().isEmpty()) {
            immediateInformationChecks.add(
                    "Review recorded condition information and independently verify it.");
        }

        medications.entries().forEach(entry ->
                medicationWarnings.add("Recorded medication: " + entry.withProvenance()));
        if (!medications.entries().isEmpty()) {
            immediateInformationChecks.add(
                    "Review recorded medication information and independently verify it.");
        }

        if (EmergencyHealthInformation.hasKnownBloodGroup(profile.getBloodGroup())) {
            bloodGroupPrecautions.add("Recorded blood group: " + profile.getBloodGroup()
                    + " — Source: " + bloodGroupSource(profile));
        } else {
            bloodGroupPrecautions.add(EmergencyHealthInformation.bloodGroupInformationGap(
                    profile.getBloodGroup()));
        }

        surgeries.entries().forEach(entry ->
                conditionConsiderations.add("Recorded surgery: " + entry.withProvenance()));
        if (!surgeries.entries().isEmpty()) {
            immediateInformationChecks.add(
                    "Review recorded surgery history and independently verify it.");
        }

        if (immediateInformationChecks.isEmpty()) {
            immediateInformationChecks.add(
                    "No specific recorded-information checks were generated; this does not confirm absence or completeness.");
        }
        if (!EmergencyHealthInformation.hasMeaningfulValue(
                profile.getEmergencyContactPhone())) {
            priorityActions.add("Emergency contact phone information is not documented.");
        }
        priorityActions.add(
            "Independently verify all patient information with the patient or source.");
        priorityActions.add(
                "This rule-based information is not a diagnosis, triage decision, or substitute for professional medical judgment.");

        return EmergencyGuidanceResponse.builder()
                .patientName(user.getFullName())
                .emergencyPriority(null)
                .immediatePrecautions(immediateInformationChecks)
                .allergyWarnings(allergyInformation)
                .conditionConsiderations(conditionConsiderations)
                .medicationWarnings(medicationWarnings)
                .bloodGroupPrecautions(bloodGroupPrecautions)
                .priorityActions(priorityActions)
                .overallGuidance(
                        "Available health information has been organized below. Missing information does not confirm absence, and the contents should be reviewed with the patient or source.")
                .disclaimer(
                        "This automated, rule-based output organizes available patient-entered and patient-approved records. It is not a clinical assessment, diagnosis, triage decision, or treatment recommendation. Healthcare professionals must independently verify all information.")
                .build();
    }

    private String bloodGroupSource(PatientHealthProfile profile) {
        return profile.getBloodGroupSourceDocumentId() == null
                ? "Health profile"
                : "Health profile; patient-approved document #"
                        + profile.getBloodGroupSourceDocumentId();
    }
}
