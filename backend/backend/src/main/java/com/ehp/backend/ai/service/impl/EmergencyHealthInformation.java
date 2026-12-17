package com.ehp.backend.ai.service.impl;

import com.ehp.backend.common.health.AllergyStatementClassifier;
import com.ehp.backend.patient.entity.PatientHealthRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class EmergencyHealthInformation {
    private static final Set<String> APPROVED_SOURCES =
            Set.of("PATIENT_ENTERED", "DOCUMENT_APPROVED", "DOCUMENT_APPROVED_EDITED");

    private EmergencyHealthInformation() {
    }

    static CategoryInformation forCategory(
            String category,
            String profileValue,
            List<PatientHealthRecord> records
    ) {
        Map<String, MutableEntry> entries = new LinkedHashMap<>();
        Map<String, MutableEntry> unknownStatements = new LinkedHashMap<>();
        Map<String, MutableEntry> uncertainStatements = new LinkedHashMap<>();
        Map<String, MutableEntry> substanceSpecificNegativeStatements = new LinkedHashMap<>();
        Set<String> noneKnownSources = new LinkedHashSet<>();

        for (String value : splitProfileValue(profileValue)) {
            addCategoryValue(category, value, "Health profile", entries, noneKnownSources,
                    unknownStatements, uncertainStatements, substanceSpecificNegativeStatements);
        }

        for (PatientHealthRecord record : records) {
            if (!category.equalsIgnoreCase(record.getCategory())
                    || !isApprovedSource(record.getSource())) {
                continue;
            }

            String value = record.getName();
            String source = sourceLabel(record);
            addCategoryValue(category, value, source, entries, noneKnownSources,
                    unknownStatements, uncertainStatements, substanceSpecificNegativeStatements);
        }

        List<Entry> result = entries.values().stream()
                .map(MutableEntry::toEntry)
                .toList();
        return new CategoryInformation(
                result,
                List.copyOf(noneKnownSources),
                unknownStatements.values().stream().map(MutableEntry::toEntry).toList(),
                uncertainStatements.values().stream().map(MutableEntry::toEntry).toList(),
                substanceSpecificNegativeStatements.values().stream()
                        .map(MutableEntry::toEntry).toList());
    }

    static boolean hasMeaningfulValue(String value) {
        if (value == null) {
            return false;
        }

        String normalized = normalize(value);
        return !normalized.isEmpty()
                && !normalized.equals("none")
                && !normalized.equals("not available")
                && !normalized.equals("n/a")
                && !normalized.equals("not provided");
    }

    static boolean hasKnownBloodGroup(String value) {
        return hasMeaningfulValue(value) && !normalize(value).equals("unknown");
    }

    static boolean isUnknownBloodGroup(String value) {
        return normalize(value).equals("unknown");
    }

    static String bloodGroupInformationGap(String value) {
        return normalize(value).equals("unknown")
                ? "Blood group is marked unknown; no blood group is recorded."
                : "Blood group information is not provided.";
    }

    static String bloodGroupDisplayValue(String value) {
        if (normalize(value).equals("unknown")) {
            return "Unknown (not recorded)";
        }
        return hasMeaningfulValue(value) ? value : "Not documented";
    }

    private static void addCategoryValue(
            String category,
            String value,
            String source,
            Map<String, MutableEntry> entries,
            Set<String> noneKnownSources,
            Map<String, MutableEntry> unknownStatements,
            Map<String, MutableEntry> uncertainStatements,
            Map<String, MutableEntry> substanceSpecificNegativeStatements
    ) {
        if ("ALLERGY".equalsIgnoreCase(category)) {
            switch (AllergyStatementClassifier.classify(value)) {
                case EXPLICIT_NONE_KNOWN -> noneKnownSources.add(source);
                case SUBSTANCE_SPECIFIC_NEGATIVE ->
                        addEntry(substanceSpecificNegativeStatements, value, source);
                case UNKNOWN -> addEntry(unknownStatements, value, source);
                case UNCERTAIN -> addEntry(uncertainStatements, value, source);
                case MISSING -> { }
                case VALUE -> {
                    if (hasMeaningfulValue(value)) {
                        addEntry(entries, value, source);
                    }
                }
            }
        } else if (hasMeaningfulValue(value)) {
            addEntry(entries, value, source);
        }
    }

    private static boolean isApprovedSource(String source) {
        return source != null
                && APPROVED_SOURCES.contains(source.trim().toUpperCase(Locale.ROOT));
    }

    private static String sourceLabel(PatientHealthRecord record) {
        if ("DOCUMENT_APPROVED".equalsIgnoreCase(record.getSource())) {
            return record.getSourceDocumentId() == null
                    ? "Document-approved information, unchanged; original source unavailable"
                    : "Document-approved information, unchanged; source document #"
                            + record.getSourceDocumentId();
        }
        if ("DOCUMENT_APPROVED_EDITED".equalsIgnoreCase(record.getSource())) {
            return record.getSourceDocumentId() == null
                    ? "Document-derived information, edited by patient; original source unavailable"
                    : "Document-derived information, edited by patient; original source document #"
                            + record.getSourceDocumentId();
        }
        return "Patient-entered record";
    }

    private static List<String> splitProfileValue(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }

        return List.of(value.split("[,;\\r\\n]+"));
    }

    private static void addEntry(
            Map<String, MutableEntry> entries,
            String value,
            String source
    ) {
        String cleanValue = value.trim().replaceAll("\\s+", " ");
        String key = normalize(cleanValue);
        entries.computeIfAbsent(key, ignored -> new MutableEntry(cleanValue))
                .sources.add(source);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip()
                .replaceAll("\\s+", " ")
                .replaceAll("[.!?]+$", "")
                .toLowerCase(Locale.ROOT);
    }

    record Entry(String value, List<String> sources) {
        String withProvenance() {
            return value + " — Source: " + String.join("; ", sources);
        }
    }

    record CategoryInformation(
            List<Entry> entries,
            List<String> noneKnownSources,
            List<Entry> unknownStatements,
            List<Entry> uncertainStatements,
            List<Entry> substanceSpecificNegativeStatements
    ) {
        boolean hasExplicitNoneKnown() {
            return !noneKnownSources.isEmpty();
        }

        boolean canReportNoKnownAllergies() {
            return hasExplicitNoneKnown()
                    && entries.isEmpty()
                    && unknownStatements.isEmpty()
                    && uncertainStatements.isEmpty();
        }

        boolean hasConflictingNoneKnownStatement() {
            return hasExplicitNoneKnown() && !entries.isEmpty();
        }

        boolean hasConflictingUnknownStatement() {
            return hasExplicitNoneKnown()
                    && (!unknownStatements.isEmpty() || !uncertainStatements.isEmpty());
        }

        boolean hasUnknownStatements() {
            return !unknownStatements.isEmpty();
        }

        boolean hasUncertainStatements() {
            return !uncertainStatements.isEmpty();
        }

        boolean hasSubstanceSpecificNegativeStatements() {
            return !substanceSpecificNegativeStatements.isEmpty();
        }

        String unknownStatementsWithProvenance() {
            return describeStatements(unknownStatements);
        }

        String uncertainStatementsWithProvenance() {
            return describeStatements(uncertainStatements);
        }

        String substanceSpecificNegativeStatementsWithProvenance() {
            return describeStatements(substanceSpecificNegativeStatements);
        }

        private String describeStatements(List<Entry> statements) {
            return statements.stream()
                    .map(Entry::withProvenance)
                    .collect(java.util.stream.Collectors.joining("; "));
        }
    }

    private static final class MutableEntry {
        private final String value;
        private final Set<String> sources = new LinkedHashSet<>();

        private MutableEntry(String value) {
            this.value = value;
        }

        private Entry toEntry() {
            return new Entry(value, new ArrayList<>(sources));
        }
    }
}
