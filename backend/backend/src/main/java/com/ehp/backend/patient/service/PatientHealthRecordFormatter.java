package com.ehp.backend.patient.service;

import com.ehp.backend.common.health.AllergyStatementClassifier;
import com.ehp.backend.patient.entity.PatientHealthRecord;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.StringJoiner;

/** Formats profile facts and sourced structured records for the existing text passport fields. */
public final class PatientHealthRecordFormatter {
    private PatientHealthRecordFormatter() { }

    public static String append(String existing, List<PatientHealthRecord> records, String category) {
        Set<String> profileFacts = profileFacts(existing);
        List<PatientHealthRecord> matching = records.stream()
                .filter(record -> category.equalsIgnoreCase(record.getCategory()))
                .filter(PatientHealthRecordFormatter::isEligibleForPublicDisplay)
                .filter(record -> !isDuplicateProfileFact(record, profileFacts))
                .toList();

        List<PatientHealthRecord> structuredRecords = new ArrayList<>();
        List<PatientHealthRecord> allergyStatements = new ArrayList<>();
        for (PatientHealthRecord record : matching) {
            if ("ALLERGY".equalsIgnoreCase(category)
                    && AllergyStatementClassifier.classify(record.getName())
                    != AllergyStatementClassifier.Classification.VALUE) {
                allergyStatements.add(record);
            } else {
                structuredRecords.add(record);
            }
        }

        StringJoiner entries = new StringJoiner("\n");
        for (PatientHealthRecord record : structuredRecords) {
            entries.add(formatRecord(record));
        }
        StringJoiner allergyEntries = new StringJoiner("\n");
        for (PatientHealthRecord record : allergyStatements) {
            allergyEntries.add(formatRecord(record));
        }

        String profileSection = existing == null || existing.isBlank()
                ? null
                : "Patient-entered profile information:\n" + existing.trim();
        List<String> recordSections = new ArrayList<>();
        if (!structuredRecords.isEmpty()) {
            recordSections.add("Structured health records:\n" + entries);
        }
        if (!allergyStatements.isEmpty()) {
            recordSections.add("Allergy statements (not positive allergy records):\n"
                    + allergyEntries);
        }
        String recordSection = recordSections.isEmpty()
                ? null
                : String.join("\n\n", recordSections);
        if (profileSection == null) return recordSection;
        if (recordSection == null) return profileSection;
        return profileSection + "\n\n" + recordSection;
    }

    private static String formatRecord(PatientHealthRecord record) {
        StringBuilder line = new StringBuilder("• ")
                .append(record.getName())
                .append(" · Source: ")
                .append(sourceLabel(record));
        add(line, record.getSeverity());
        add(line, record.getDosage());
        add(line, record.getFrequency());
        if (record.getEventDate() != null) add(line, "Event date " + record.getEventDate());
        if (record.getStartDate() != null) add(line, "Start date " + record.getStartDate());
        add(line, record.getProvider() == null ? null : "Provider " + record.getProvider());
        if ("PATIENT_ENTERED".equalsIgnoreCase(record.getSource())) {
            add(line, record.getDescription());
            add(line, record.getNotes());
        }
        return line.toString();
    }

    private static Set<String> profileFacts(String existing) {
        if (existing == null || existing.isBlank()) return Set.of();
        Set<String> facts = new HashSet<>();
        Arrays.stream(existing.split("[,;\\r\\n]+"))
                .map(PatientHealthRecordFormatter::normalizeFact)
                .filter(value -> !value.isEmpty())
                .forEach(facts::add);
        return facts;
    }

    private static String normalizeFact(String value) {
        return value == null
                ? ""
                : value.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static boolean isDuplicateProfileFact(
            PatientHealthRecord record,
            Set<String> profileFacts
    ) {
        return profileFacts.contains(normalizeFact(record.getName()))
                && !hasDistinctRecordDetails(record);
    }

    private static boolean hasDistinctRecordDetails(PatientHealthRecord record) {
        return record.getSeverity() != null
                || record.getDosage() != null
                || record.getFrequency() != null
                || record.getEventDate() != null
                || record.getStartDate() != null
                || record.getProvider() != null
                || record.getDescription() != null
                || record.getNotes() != null
                || record.getLabValue() != null
                || record.getUnit() != null
                || record.getReferenceRange() != null;
    }

    private static boolean isEligibleForPublicDisplay(PatientHealthRecord record) {
        String source = record.getSource();
        if (source == null) return true;
        String normalized = source.trim().toUpperCase(Locale.ROOT);
        return !normalized.contains("PENDING")
                && !normalized.contains("REJECTED")
                && (!normalized.startsWith("DOCUMENT_")
                        || normalized.equals("DOCUMENT_APPROVED")
                        || normalized.equals("DOCUMENT_APPROVED_EDITED"));
    }

    private static String sourceLabel(PatientHealthRecord record) {
        String source = record.getSource();
        String normalized = source == null ? "" : source.trim().toUpperCase(Locale.ROOT);
        if ("PATIENT_ENTERED".equals(normalized)) {
            return "Patient-entered information";
        }
        if ("DOCUMENT_APPROVED".equals(normalized)) {
            return record.getSourceDocumentId() == null
                    ? "Document-approved information, unchanged; original source unavailable"
                    : "Document-approved information, unchanged; source document #"
                            + record.getSourceDocumentId();
        }
        if ("DOCUMENT_APPROVED_EDITED".equals(normalized)) {
            return record.getSourceDocumentId() == null
                    ? "Document-derived information, edited by patient; original source unavailable"
                    : "Document-derived information, edited by patient; original source document #"
                            + record.getSourceDocumentId();
        }
        return "Source not recorded";
    }

    private static void add(StringBuilder line, String value) {
        if (value != null && !value.isBlank()) line.append(" · ").append(value.trim());
    }
}
