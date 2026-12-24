package com.ehp.backend.ai.service.impl;

import com.ehp.backend.ai.dto.AiEmergencyRiskResponse;
import com.ehp.backend.ai.dto.AiHealthSummaryResponse;
import com.ehp.backend.ai.dto.EmergencyGuidanceResponse;
import com.ehp.backend.common.health.AllergyStatementClassifier;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmergencyHealthDecisionSupportServiceImplTest {
    private static final String EMAIL = "patient@example.test";
    private static final long OWNER_ID = 52L;

    @Mock
    private UserRepository users;

    @Mock
    private PatientHealthProfileRepository profiles;

    @Mock
    private PatientHealthRecordRepository records;

    private AiHealthSummaryServiceImpl summaryService;
    private AiEmergencyRiskServiceImpl riskService;
    private EmergencyGuidanceServiceImpl guidanceService;
    private User owner;

    @BeforeEach
    void setUp() {
        owner = User.builder()
                .id(OWNER_ID)
                .email(EMAIL)
                .fullName("Test Patient")
                .build();
        summaryService = new AiHealthSummaryServiceImpl(users, profiles, records);
        riskService = new AiEmergencyRiskServiceImpl(users, profiles, records);
        guidanceService = new EmergencyGuidanceServiceImpl(users, profiles, records);

        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(owner));
        lenient().when(profiles.findByUserId(OWNER_ID))
                .thenReturn(Optional.of(profile(null, null, null, null, null)));
        lenient().when(records.findByUserIdOrderByCreatedAtDesc(OWNER_ID))
                .thenReturn(List.of());
    }

    @Test
    void noneKnownVariationsAreExplicitNegativeStatementsAcrossAllServices() {
        for (String value : List.of(
                "None known",
                "  nOnE    kNoWn  ",
                " NONE KNOWN. ",
                "No allergies",
                "No known allergies",
                "No known allergy",
                "No allergies known",
                "  NO   KNOWN ALLERGIES.  ",
                "NKDA",
                "NKA",
                "None",
                "No allergy",
                "No known drug allergies",
                "No known drug allergy",
                "Denies allergy",
                "Denies allergies"
        )) {
            useProfile(profile(value, null, null, null, null));

            AiHealthSummaryResponse summary =
                    summaryService.generateHealthSummary(EMAIL);
            AiEmergencyRiskResponse risk =
                    riskService.generateEmergencyRiskAnalysis(EMAIL);
            EmergencyGuidanceResponse guidance =
                    guidanceService.generateEmergencyGuidance(EMAIL);

            assertTrue(containsIgnoreCase(
                    summary.getCriticalAlerts(), "patient reports no known allergies"));
            assertTrue(containsIgnoreCase(
                    risk.getCriticalFactors(), "patient reports no known allergies"));
            assertTrue(containsIgnoreCase(
                    guidance.getAllergyWarnings(), "patient reports no known allergies"));
            assertFalse(containsIgnoreCase(
                    summary.getCriticalAlerts(), "recorded allergy: none known"));
            assertFalse(containsIgnoreCase(
                    risk.getInformationGaps(), "allergy information"));
        }
    }

    @Test
    void unknownAndUnconfirmedAllergyStatementsAreNotReportedAsNegativeOrConfirmed() {
        for (String value : List.of(
                "Allergy status unknown",
                "Allergies not documented",
                "Possible allergy",
                "Possible allergy to penicillin",
                "Suspected allergy",
                "Suspected allergy to penicillin",
                "Likely allergy to penicillin",
                "Probable allergy",
                "Questionable allergy",
                "Cannot rule out allergy to penicillin",
                "Possible allergic reaction to peanuts",
                "Penicillin allergy cannot be ruled out",
                "Penicillin allergy is unlikely",
                "Unlikely allergy to penicillin"
        )) {
            useProfile(profile(value, null, null, null, null));

            AiHealthSummaryResponse summary =
                    summaryService.generateHealthSummary(EMAIL);
            AiEmergencyRiskResponse risk =
                    riskService.generateEmergencyRiskAnalysis(EMAIL);
            EmergencyGuidanceResponse guidance =
                    guidanceService.generateEmergencyGuidance(EMAIL);

            assertFalse(containsIgnoreCase(
                    summary.getCriticalAlerts(), "patient reports no known allergies"));
            assertFalse(containsIgnoreCase(
                    risk.getCriticalFactors(), "patient reports no known allergies"));
            assertFalse(containsIgnoreCase(
                    guidance.getAllergyWarnings(), "patient reports no known allergies"));
            assertFalse(containsIgnoreCase(
                    summary.getCriticalAlerts(), "recorded allergy: " + value));
            boolean uncertain = AllergyStatementClassifier.classify(value)
                    == AllergyStatementClassifier.Classification.UNCERTAIN;
            assertTrue(containsIgnoreCase(
                    summary.getCriticalAlerts(),
                    uncertain ? "unconfirmed allergy" : "unknown"),
                    "statement: " + value + "; alerts: " + summary.getCriticalAlerts());
            assertTrue(containsIgnoreCase(
                    guidance.getAllergyWarnings(),
                    uncertain ? "unconfirmed allergy" : "unknown"),
                    "statement: " + value + "; warnings: " + guidance.getAllergyWarnings());
        }
    }

    @Test
    void blankAllergyDataRemainsUnknownRatherThanNoneKnown() {
        useProfile(profile("  ", null, null, null, null));

        AiHealthSummaryResponse summary =
                summaryService.generateHealthSummary(EMAIL);
        AiEmergencyRiskResponse risk =
                riskService.generateEmergencyRiskAnalysis(EMAIL);
        EmergencyGuidanceResponse guidance =
                guidanceService.generateEmergencyGuidance(EMAIL);

        assertTrue(containsIgnoreCase(
                summary.getCriticalAlerts(), "absence is not confirmed"));
        assertTrue(containsIgnoreCase(
                risk.getInformationGaps(), "allergy information is not documented"));
        assertTrue(containsIgnoreCase(
                guidance.getAllergyWarnings(), "absence is not confirmed"));
        assertFalse(containsIgnoreCase(
                summary.getCriticalAlerts(), "patient reports no known allergies"));
    }

    @Test
    void actualAndApprovedRecordsAreIncludedOnceWithProvenanceAndUnapprovedRowsAreIgnored() {
        useProfile(profile("Peanuts", null, null, null, null));
        when(records.findByUserIdOrderByCreatedAtDesc(OWNER_ID)).thenReturn(List.of(
                record("ALLERGY", "Peanuts", "DOCUMENT_APPROVED", 41L),
                record("CONDITION", "Asthma", "DOCUMENT_APPROVED", 42L),
                record("MEDICATION", "Metformin", "PATIENT_ENTERED", null),
                record("SURGERY", "Appendectomy", "DOCUMENT_APPROVED", 43L),
                record("ALLERGY", "Latex", "DOCUMENT_PENDING", 44L),
                record("MEDICATION", "Rejected medicine", "DOCUMENT_REJECTED", 45L)
        ));

        AiHealthSummaryResponse summary =
                summaryService.generateHealthSummary(EMAIL);
        AiEmergencyRiskResponse risk =
                riskService.generateEmergencyRiskAnalysis(EMAIL);
        EmergencyGuidanceResponse guidance =
                guidanceService.generateEmergencyGuidance(EMAIL);

        assertEquals(1, countContaining(summary.getCriticalAlerts(), "Peanuts"));
        assertTrue(containsIgnoreCase(
                summary.getCriticalAlerts(),
                "Document-approved information, unchanged; source document #41"));
        assertTrue(containsIgnoreCase(summary.getMedicalConditions(), "Asthma"));
        assertTrue(containsIgnoreCase(summary.getMedicalConditions(), "Appendectomy"));
        assertTrue(containsIgnoreCase(summary.getCurrentMedications(), "Metformin"));
        assertFalse(containsIgnoreCase(summary.getCriticalAlerts(), "Latex"));
        assertFalse(containsIgnoreCase(summary.getCurrentMedications(), "Rejected medicine"));

        assertTrue(containsIgnoreCase(risk.getCriticalFactors(), "Asthma"));
        assertTrue(containsIgnoreCase(
                risk.getCriticalFactors(),
                "Document-approved information, unchanged; source document #42"));
        assertTrue(containsIgnoreCase(guidance.getConditionConsiderations(), "Asthma"));
        assertTrue(containsIgnoreCase(guidance.getMedicationWarnings(), "Metformin"));
        verify(records, org.mockito.Mockito.times(3))
                .findByUserIdOrderByCreatedAtDesc(OWNER_ID);
    }

    @Test
    void editedDocumentDerivedRecordsRemainAvailableWithAccurateProvenance() {
        useProfile(profile(null, null, null, null, null));
        when(records.findByUserIdOrderByCreatedAtDesc(OWNER_ID)).thenReturn(List.of(
                record("ALLERGY", "Amoxicillin", "DOCUMENT_APPROVED_EDITED", 67L)
        ));

        AiHealthSummaryResponse summary =
                summaryService.generateHealthSummary(EMAIL);
        AiEmergencyRiskResponse risk =
                riskService.generateEmergencyRiskAnalysis(EMAIL);
        EmergencyGuidanceResponse guidance =
                guidanceService.generateEmergencyGuidance(EMAIL);

        assertTrue(containsIgnoreCase(
                summary.getCriticalAlerts(), "Recorded allergy: Amoxicillin"));
        assertTrue(containsIgnoreCase(
                summary.getCriticalAlerts(), "edited by patient; original source document #67"));
        assertTrue(containsIgnoreCase(
                risk.getCriticalFactors(), "edited by patient; original source document #67"));
        assertTrue(containsIgnoreCase(
                guidance.getAllergyWarnings(), "edited by patient; original source document #67"));
        assertFalse(containsIgnoreCase(
                summary.getCriticalAlerts(), "Document-approved information, unchanged"));
    }

    @Test
    void recordedAllergyIsNotSuppressedByNoneKnownProfileText() {
        useProfile(profile("No known allergies", null, null, null, null));
        when(records.findByUserIdOrderByCreatedAtDesc(OWNER_ID)).thenReturn(List.of(
                record("ALLERGY", "Peanuts", "DOCUMENT_APPROVED", 46L)
        ));

        AiHealthSummaryResponse summary =
                summaryService.generateHealthSummary(EMAIL);
        AiEmergencyRiskResponse risk =
                riskService.generateEmergencyRiskAnalysis(EMAIL);
        EmergencyGuidanceResponse guidance =
                guidanceService.generateEmergencyGuidance(EMAIL);

        assertTrue(containsIgnoreCase(summary.getCriticalAlerts(), "Recorded allergy: Peanuts"));
        assertTrue(containsIgnoreCase(summary.getCriticalAlerts(), "conflicting information"));
        assertTrue(containsIgnoreCase(risk.getCriticalFactors(), "Recorded allergy: Peanuts"));
        assertTrue(containsIgnoreCase(risk.getInformationGaps(), "conflicting information"));
        assertTrue(containsIgnoreCase(guidance.getAllergyWarnings(), "Recorded allergy: Peanuts"));
        assertTrue(containsIgnoreCase(guidance.getAllergyWarnings(), "conflicting information"));
    }

    @Test
    void substanceSpecificNegativeDoesNotBecomePositiveOrHideConfirmedAllergyProvenance() {
        useProfile(profile(null, null, null, null, null));
        when(records.findByUserIdOrderByCreatedAtDesc(OWNER_ID)).thenReturn(List.of(
                record("ALLERGY", "Penicillin", "DOCUMENT_APPROVED", 61L),
                record("ALLERGY", "No known allergy to aspirin", "PATIENT_ENTERED", null)
        ));

        AiHealthSummaryResponse summary =
                summaryService.generateHealthSummary(EMAIL);
        AiEmergencyRiskResponse risk =
                riskService.generateEmergencyRiskAnalysis(EMAIL);
        EmergencyGuidanceResponse guidance =
                guidanceService.generateEmergencyGuidance(EMAIL);

        assertTrue(containsIgnoreCase(summary.getCriticalAlerts(), "Recorded allergy: Penicillin"));
        assertTrue(containsIgnoreCase(
                summary.getCriticalAlerts(),
                "Document-approved information, unchanged; source document #61"));
        assertTrue(containsIgnoreCase(
                summary.getCriticalAlerts(), "No known allergy to aspirin"));
        assertTrue(containsIgnoreCase(summary.getCriticalAlerts(), "Patient-entered record"));
        assertFalse(containsIgnoreCase(
                summary.getCriticalAlerts(), "Patient reports no known allergies"));

        assertTrue(containsIgnoreCase(risk.getCriticalFactors(), "Recorded allergy: Penicillin"));
        assertTrue(containsIgnoreCase(
                risk.getCriticalFactors(),
                "Document-approved information, unchanged; source document #61"));
        assertTrue(containsIgnoreCase(
                risk.getInformationGaps(), "No known allergy to aspirin"));
        assertFalse(containsIgnoreCase(
                risk.getCriticalFactors(), "Patient reports no known allergies"));

        assertTrue(containsIgnoreCase(
                guidance.getAllergyWarnings(), "Recorded allergy: Penicillin"));
        assertTrue(containsIgnoreCase(
                guidance.getAllergyWarnings(), "No known allergy to aspirin"));
        assertTrue(containsIgnoreCase(
                guidance.getAllergyWarnings(), "Patient-entered record"));
        assertFalse(containsIgnoreCase(
                guidance.getAllergyWarnings(), "Patient reports no known allergies"));
    }

    @Test
    void newNegativeAndUncertainFormsDoNotSuppressAConfirmedAllergy() {
        for (String statement : List.of(
                "NKDA", "NKA", "None", "No known drug allergies", "Denies allergies",
                "Not allergic to aspirin", "Likely allergy to penicillin",
                "Probable allergy", "Questionable allergy",
                "Cannot rule out allergy to penicillin",
                "Possible allergic reaction to peanuts",
                "Penicillin allergy cannot be ruled out",
                "Penicillin allergy is unlikely",
                "No known allergy to penicillin, but hives after aspirin")) {
            useProfile(profile(statement, null, null, null, null));
            when(records.findByUserIdOrderByCreatedAtDesc(OWNER_ID)).thenReturn(List.of(
                    record("ALLERGY", "Peanut allergy", "DOCUMENT_APPROVED", 62L)
            ));

            AiHealthSummaryResponse summary =
                    summaryService.generateHealthSummary(EMAIL);
            AiEmergencyRiskResponse risk =
                    riskService.generateEmergencyRiskAnalysis(EMAIL);
            EmergencyGuidanceResponse guidance =
                    guidanceService.generateEmergencyGuidance(EMAIL);

            assertTrue(containsIgnoreCase(summary.getCriticalAlerts(), "Recorded allergy: Peanut allergy"));
            assertTrue(containsIgnoreCase(
                    summary.getCriticalAlerts(),
                    "Document-approved information, unchanged; source document #62"));
            assertTrue(containsIgnoreCase(risk.getCriticalFactors(), "Recorded allergy: Peanut allergy"));
            assertTrue(containsIgnoreCase(
                    risk.getCriticalFactors(),
                    "Document-approved information, unchanged; source document #62"));
            assertTrue(containsIgnoreCase(guidance.getAllergyWarnings(), "Recorded allergy: Peanut allergy"));
            assertTrue(containsIgnoreCase(
                    guidance.getAllergyWarnings(),
                    "Document-approved information, unchanged; source document #62"));
            assertFalse(containsIgnoreCase(summary.getCriticalAlerts(), "Patient reports no known allergies"));
            assertFalse(containsIgnoreCase(risk.getCriticalFactors(), "Patient reports no known allergies"));
            assertFalse(containsIgnoreCase(guidance.getAllergyWarnings(), "Patient reports no known allergies"));
        }
    }

    @Test
    void unknownBloodGroupVariantsAreNotPresentedAsRecorded() {
        for (String value : List.of("Unknown", " unknown ", "UNKNOWN.")) {
            useProfile(profile(null, null, null, value, null));

            AiHealthSummaryResponse summary =
                    summaryService.generateHealthSummary(EMAIL);
            AiEmergencyRiskResponse risk =
                    riskService.generateEmergencyRiskAnalysis(EMAIL);
            EmergencyGuidanceResponse guidance =
                    guidanceService.generateEmergencyGuidance(EMAIL);

            assertEquals("Unknown (not recorded)", summary.getBloodGroup());
            assertTrue(summary.getSummary().contains("Blood group is marked unknown"));
            assertFalse(containsIgnoreCase(summary.getCriticalAlerts(), "Blood group:"));
            assertTrue(containsIgnoreCase(summary.getEmergencyRecommendations(), "marked unknown"));
            assertTrue(containsIgnoreCase(risk.getInformationGaps(), "marked unknown"));
            assertFalse(containsIgnoreCase(risk.getCriticalFactors(), "Blood group:"));
            assertTrue(containsIgnoreCase(guidance.getBloodGroupPrecautions(), "marked unknown"));
        }
    }

    @Test
    void recordedBloodGroupsRemainAvailableAndBlankBloodGroupsRemainUnrecorded() {
        useProfile(profile(null, null, null, "A+", null));

        AiHealthSummaryResponse recordedSummary =
                summaryService.generateHealthSummary(EMAIL);
        AiEmergencyRiskResponse recordedRisk =
                riskService.generateEmergencyRiskAnalysis(EMAIL);
        EmergencyGuidanceResponse recordedGuidance =
                guidanceService.generateEmergencyGuidance(EMAIL);

        assertEquals("A+", recordedSummary.getBloodGroup());
        assertTrue(containsIgnoreCase(recordedSummary.getCriticalAlerts(), "Blood group: A+"));
        assertTrue(containsIgnoreCase(recordedRisk.getCriticalFactors(), "Blood group: A+"));
        assertTrue(containsIgnoreCase(recordedGuidance.getBloodGroupPrecautions(), "Blood group: A+"));

        useProfile(profile(null, null, null, "  ", null));
        AiHealthSummaryResponse blankSummary =
                summaryService.generateHealthSummary(EMAIL);
        assertEquals("Not documented", blankSummary.getBloodGroup());
        assertFalse(blankSummary.getSummary().contains("Blood group is marked unknown"));
    }

    @Test
    void riskResponseSeparatesMissingInformationAndDoesNotReturnAClinicalScore() {
        useProfile(profile(null, null, null, null, null));

        AiEmergencyRiskResponse response =
                riskService.generateEmergencyRiskAnalysis(EMAIL);

        assertNull(response.getRiskScore());
        assertNull(response.getRiskLevel());
        assertTrue(containsIgnoreCase(response.getInformationGaps(), "blood group"));
        assertTrue(containsIgnoreCase(response.getInformationGaps(), "emergency contact"));
        assertTrue(containsIgnoreCase(response.getInformationGaps(), "allergy"));
        assertFalse(containsIgnoreCase(response.getCriticalFactors(), "not provided"));
        assertTrue(response.getAiAssessment().contains("does not calculate"));
        assertTrue(response.getDisclaimer().contains("rule-based"));
        assertFalse(response.getDisclaimer().toLowerCase().contains("treatment advice"));
    }

    @Test
    void legacyPriorityFieldsRemainNullAndOutputsUseInformationalTerminology() {
        useProfile(profile("None known", "Asthma", "Metformin", "A+", "555-0100"));

        AiHealthSummaryResponse summary =
                summaryService.generateHealthSummary(EMAIL);
        EmergencyGuidanceResponse guidance =
                guidanceService.generateEmergencyGuidance(EMAIL);
        AiEmergencyRiskResponse risk =
                riskService.generateEmergencyRiskAnalysis(EMAIL);

        assertNull(summary.getEmergencyPriority());
        assertNull(guidance.getEmergencyPriority());
        assertNull(risk.getRiskScore());
        assertNull(risk.getRiskLevel());
        assertTrue(summary.getSummary().contains("available health information"));
        assertTrue(guidance.getOverallGuidance().contains("Available health information"));
        assertTrue(guidance.getDisclaimer().contains("not a clinical assessment"));
        assertFalse(summary.getSummary().matches("(?s).*\\b(HIGH|MODERATE|LOW|STANDARD)\\b.*"));
        assertFalse(guidance.getOverallGuidance().matches("(?s).*\\b(HIGH|MODERATE|LOW|STANDARD)\\b.*"));
    }

    private void useProfile(PatientHealthProfile profile) {
        when(profiles.findByUserId(OWNER_ID)).thenReturn(Optional.of(profile));
    }

    private PatientHealthProfile profile(
            String allergies,
            String conditions,
            String medications,
            String bloodGroup,
            String contactPhone
    ) {
        return PatientHealthProfile.builder()
                .user(owner)
                .allergies(allergies)
                .chronicDiseases(conditions)
                .currentMedications(medications)
                .bloodGroup(bloodGroup)
                .emergencyContactPhone(contactPhone)
                .build();
    }

    private PatientHealthRecord record(
            String category,
            String name,
            String source,
            Long sourceDocumentId
    ) {
        return PatientHealthRecord.builder()
                .user(owner)
                .category(category)
                .name(name)
                .source(source)
                .sourceDocumentId(sourceDocumentId)
                .build();
    }

    private boolean containsIgnoreCase(List<String> values, String expected) {
        return values.stream().anyMatch(value ->
                value.toLowerCase().contains(expected.toLowerCase()));
    }

    private long countContaining(List<String> values, String expected) {
        return values.stream().filter(value ->
                value.toLowerCase().contains(expected.toLowerCase())).count();
    }
}
