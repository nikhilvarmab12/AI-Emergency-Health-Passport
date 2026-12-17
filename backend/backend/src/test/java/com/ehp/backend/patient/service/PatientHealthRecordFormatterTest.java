package com.ehp.backend.patient.service;

import com.ehp.backend.patient.entity.PatientHealthRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatientHealthRecordFormatterTest {
    @Test
    void identifiesPatientEnteredAndDocumentApprovedFactsWithMetadata() {
        PatientHealthRecord patientEntered = record("Penicillin", "PATIENT_ENTERED", null);
        patientEntered.setSeverity("Severe");
        patientEntered.setEventDate(LocalDate.of(2024, 3, 5));
        patientEntered.setProvider("Clinic");
        patientEntered.setDescription("Patient reported rash");

        PatientHealthRecord documentApproved =
                record("Latex", "DOCUMENT_APPROVED", 78L);
        documentApproved.setDescription("Private source document excerpt must not be exposed");

        String result = PatientHealthRecordFormatter.append(
                null, List.of(patientEntered, documentApproved), "ALLERGY");

        assertTrue(result.contains(
                "Latex · Source: Document-approved information, unchanged; source document #78"));
        assertTrue(result.contains("Penicillin · Source: Patient-entered information"));
        assertTrue(result.contains("Event date 2024-03-05"));
        assertTrue(result.contains("Provider Clinic"));
        assertTrue(result.contains("Patient reported rash"));
        assertFalse(result.contains("Private source document excerpt"));
    }

    @Test
    void labelsEditedAndUnavailableDocumentProvenanceWithoutClaimingEditedValueWasApproved() {
        PatientHealthRecord edited = record("Amoxicillin", "DOCUMENT_APPROVED_EDITED", 42L);
        edited.setDescription("Private source document excerpt must not be exposed");
        String result = PatientHealthRecordFormatter.append(
                null,
                List.of(
                        record("Penicillin", "DOCUMENT_APPROVED", 42L),
                        edited,
                        record("Unchanged without source", "DOCUMENT_APPROVED", null),
                        record("Edited without source", "DOCUMENT_APPROVED_EDITED", null)),
                "ALLERGY");

        assertTrue(result.contains(
                "Penicillin · Source: Document-approved information, unchanged; source document #42"));
        assertTrue(result.contains(
                "Amoxicillin · Source: Document-derived information, edited by patient; original source document #42"));
        assertFalse(result.contains(
                "Amoxicillin · Source: Document-approved information, unchanged"));
        assertTrue(result.contains(
                "Unchanged without source · Source: Document-approved information, unchanged; original source unavailable"));
        assertTrue(result.contains(
                "Edited without source · Source: Document-derived information, edited by patient; original source unavailable"));
        assertFalse(result.contains("Private source document excerpt"));
    }

    @Test
    void usesNeutralLabelForMissingOrUnrecognizedProvenance() {
        String result = PatientHealthRecordFormatter.append(
                null,
                List.of(record("Unknown source fact", null, null),
                        record("Other source fact", "IMPORTED", null)),
                "ALLERGY");

        assertTrue(result.contains("Unknown source fact · Source: Source not recorded"));
        assertTrue(result.contains("Other source fact · Source: Source not recorded"));
    }

    @Test
    void deduplicatesExactProfileFactsButKeepsSimilarDistinctFactsAndSources() {
        PatientHealthRecord duplicate = record("  peanuts  ", "PATIENT_ENTERED", null);
        PatientHealthRecord distinct = record("Peanut oil", "DOCUMENT_APPROVED", 91L);
        PatientHealthRecord separatelyDatedFact =
                record("Peanuts", "PATIENT_ENTERED", null);
        separatelyDatedFact.setEventDate(LocalDate.of(2022, 6, 1));
        String result = PatientHealthRecordFormatter.append(
                "Peanuts, Latex", List.of(duplicate, distinct, separatelyDatedFact), "ALLERGY");

        assertEquals(2, occurrences(result, "Peanuts"));
        assertTrue(result.contains("Event date 2022-06-01"));
        assertTrue(result.contains("Latex"));
        assertTrue(result.contains(
                "Peanut oil · Source: Document-approved information, unchanged; source document #91"));
        assertTrue(result.contains("Patient-entered profile information:"));
    }

    @Test
    void pendingAndRejectedDocumentRecordsAreExcluded() {
        String result = PatientHealthRecordFormatter.append(
                null,
                List.of(record("Pending fact", "DOCUMENT_PENDING", 12L),
                        record("Rejected fact", "DOCUMENT_REJECTED", 13L),
                        record("Approved fact", "DOCUMENT_APPROVED", 14L)),
                "ALLERGY");

        assertFalse(result.contains("Pending fact"));
        assertFalse(result.contains("Rejected fact"));
        assertTrue(result.contains("Approved fact"));
    }

    @Test
    void keepsNegativeAllergyStatementsContextualAndConfirmedFactsWithProvenance() {
        String result = PatientHealthRecordFormatter.append(
                "No known allergy to penicillin",
                List.of(
                        record("Penicillin allergy", "DOCUMENT_APPROVED", 101L),
                        record("No allergy to aspirin", "PATIENT_ENTERED", null),
                        record("Possible allergy to latex", "PATIENT_ENTERED", null)),
                "ALLERGY");

        assertTrue(result.contains("Patient-entered profile information:\n"
                + "No known allergy to penicillin"));
        assertTrue(result.contains(
                "Structured health records:\n• Penicillin allergy · Source: Document-approved information, unchanged; source document #101"));
        assertTrue(result.contains("Allergy statements (not positive allergy records):"));
        assertTrue(result.contains("No allergy to aspirin · Source: Patient-entered information"));
        assertTrue(result.contains("Possible allergy to latex · Source: Patient-entered information"));
        assertFalse(result.contains("Structured health records:\n• No allergy to aspirin"));
    }

    @Test
    void presentsNewNegativeAndUncertainAllergyFormsAsContextNotPositiveFacts() {
        for (String statement : List.of(
                "NKDA",
                "NKA",
                "None",
                "No allergy",
                "No known drug allergies",
                "No known drug allergy",
                "Denies allergy",
                "Denies allergies",
                "Denies penicillin allergy",
                "Not allergic to aspirin",
                "Likely allergy to penicillin",
                "Probable allergy",
                "Questionable allergy",
                "Cannot rule out allergy to penicillin",
                "Possible allergic reaction to peanuts",
                "Penicillin allergy cannot be ruled out",
                "Penicillin allergy is unlikely",
                "Unlikely allergy to penicillin",
                "No known allergy to penicillin, but hives after aspirin")) {
            String result = PatientHealthRecordFormatter.append(
                    null, List.of(record(statement, "DOCUMENT_APPROVED", 102L)), "ALLERGY");

            assertTrue(result.contains("Allergy statements (not positive allergy records):"), statement);
            assertTrue(result.contains(
                    statement + " · Source: Document-approved information, unchanged; source document #102"),
                    statement);
            assertFalse(result.contains("Structured health records:\n• " + statement), statement);
        }
    }

    private PatientHealthRecord record(String name, String source, Long sourceDocumentId) {
        return PatientHealthRecord.builder()
                .category("ALLERGY")
                .name(name)
                .source(source)
                .sourceDocumentId(sourceDocumentId)
                .build();
    }

    private int occurrences(String value, String needle) {
        int count = 0;
        int index = 0;
        while ((index = value.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
