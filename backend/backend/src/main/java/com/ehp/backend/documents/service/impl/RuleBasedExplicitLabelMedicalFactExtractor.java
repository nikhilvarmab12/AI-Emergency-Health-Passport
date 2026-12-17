package com.ehp.backend.documents.service.impl;

import com.ehp.backend.documents.entity.ExtractionCategory;
import com.ehp.backend.documents.service.ExtractedMedicalFact;
import com.ehp.backend.documents.service.ExtractedPageText;
import com.ehp.backend.documents.service.ExplicitLabelMedicalFactExtractor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Arrays;
import java.util.Comparator;

/** Extracts only values following explicit labels; it performs no diagnosis inference. */
@Component
public class RuleBasedExplicitLabelMedicalFactExtractor implements ExplicitLabelMedicalFactExtractor {
    private static final Pattern INLINE_LABEL = Pattern.compile("^(.+?)\\s*(?::|=|\\s+-\\s+)\\s*(.*)$");
    private static final Pattern LAB_RESULT = Pattern.compile(
            "(?i)^\\s*(.{2,100}?)\\s*(?:=|:|\\s+-\\s+)\\s*([-+]?[0-9]+(?:\\.[0-9]+)?)\\s*([A-Za-zµμ/%0-9.^-]{0,24})\\s*(?:\\(\\s*(?:reference(?:\\s+range)?\\s*:?\\s*)?([^)]{1,100})\\))?\\s*$");
    private static final Pattern BLOOD_GROUP = Pattern.compile(
            "(?i)^\\s*(AB|A|B|O)\\s*(positive|negative|\\+|-)\\s*(?:\\(\\s*(?:AB|A|B|O)[+-]\\s*\\))?\\s*$");
     private static final Pattern EXPLICIT_NEGATIVE_SURGERY = Pattern.compile(
        "(?i)^(?:none(?:\\s+reported(?:\\b.*)?)?|nil|n/?a|not applicable|not reported"
                + "|no\\s+(?:(?:known|previous|prior|past)\\s+)?(?:history\\s+of\\s+)?"
                + "(?:surgery|surgeries|surgical procedures?)(?:\\b.*)?"
                + "|no\\s+(?:(?:known|previous|prior|past)\\s+)?surgical\\s+history(?:\\b.*)?"
                + "|never\\s+(?:had|underwent)\\s+(?:any\\s+)?surgery(?:\\b.*)?)$");
    private static final Map<String, Label> LABELS = createLabels();
        private static final List<String> SORTED_LABEL_NAMES = LABELS.keySet().stream()
        .sorted(Comparator.comparingInt(String::length).reversed())
        .toList();
    @Override
    public List<ExtractedMedicalFact> extract(List<ExtractedPageText> pages) {
        List<ExtractedMedicalFact> facts = new ArrayList<>();
        for (ExtractedPageText page : pages) {
            String[] lines = page.text().split("\\R", -1);
            LabResultBuilder labResult = null;
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].strip();
                if (line.isEmpty()) continue;

                if (isLegacyLabResult(line)) {
                    if (labResult != null) {
                        addLabResult(facts, labResult, page.pageNumber());
                        labResult = null;
                    }
                    String legacyValue = parseLabel(line).value();
                    if (legacyValue == null) continue;
                    Matcher matcher = LAB_RESULT.matcher(legacyValue);
                    if (matcher.matches()) {
                        facts.add(new ExtractedMedicalFact(ExtractionCategory.LAB_RESULT,
                                clean(matcher.group(1)), null, null, clean(matcher.group(2)),
                                clean(matcher.group(3)), clean(matcher.group(4)), page.pageNumber(), excerpt(line)));
                    }
                    continue;
                }

                ParsedLabel parsed = parseLabel(line);
                if (parsed == null) continue;

                String value = parsed.value();
                String source = line;
                if (value == null || value.isBlank()) {
                    int next = nextNonEmptyLine(lines, i + 1);
                    if (next < 0 || parseLabel(lines[next].strip()) != null || isLegacyLabResult(lines[next].strip())) {
                        if (!parsed.label().kind().isLabField() && labResult != null) {
                            addLabResult(facts, labResult, page.pageNumber());
                            labResult = null;
                        }
                        continue;
                    }
                    value = lines[next].strip();
                    source += "\n" + value;
                    i = next;
                }
                value = clean(value);
                if (value == null) continue;

                if (parsed.label().kind().isLabField()) {
                    if (parsed.label().kind() == LabelKind.TEST_NAME
                            && labResult != null && labResult.testName != null) {
                        addLabResult(facts, labResult, page.pageNumber());
                        labResult = null;
                    }
                    if (labResult == null) labResult = new LabResultBuilder();
                    labResult.set(parsed.label().kind(), value, source);
                    continue;
                }

                if (labResult != null) {
                    addLabResult(facts, labResult, page.pageNumber());
                    labResult = null;
                }
                addFact(facts, parsed.label(), value, source, page.pageNumber());
            }
            if (labResult != null) addLabResult(facts, labResult, page.pageNumber());
        }
        return facts;

    }


    private static Map<String, Label> createLabels() {
        Map<String, Label> labels = new HashMap<>();
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.PATIENT_NAME),
                "patient name", "name of patient");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.REPORT_DATE),
                "report date", "date of report", "collected on");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.BLOOD_GROUP),
                "blood group", "blood type");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.ALLERGY),
                "allergy", "allergies", "known allergy", "known allergies");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.MEDICATION),
                "medication", "medications", "current medication", "current medications", "prescription");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.CONDITION),
                "condition", "chronic condition", "chronic conditions", "medical conditions",
                "documented conditions");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.SURGERY),
                "surgery", "past surgery", "surgeries", "surgical history", "procedures");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.DOCTOR), "doctor", "physician", "provider");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.HOSPITAL), "hospital", "clinic");
        addLabels(labels, new Label(LabelKind.FACT, ExtractionCategory.OBSERVATION),
                "observation", "clinical observation");
        addLabels(labels, new Label(LabelKind.TEST_NAME, null), "test name");
        addLabels(labels, new Label(LabelKind.LAB_VALUE, null), "lab value");
        addLabels(labels, new Label(LabelKind.UNIT, null), "unit");
        addLabels(labels, new Label(LabelKind.REFERENCE_RANGE, null), "reference range");
        addLabels(labels, new Label(LabelKind.LEGACY_LAB_RESULT, null), "lab result", "test result");
        return Map.copyOf(labels);
    }

    private static void addLabels(Map<String, Label> labels, Label label, String... names) {
        for (String name : names) labels.put(normalizeLabel(name), label);
    }

    private static String normalizeLabel(String value) {
        return value.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private ParsedLabel parseLabel(String line) {
    // First preserve the existing colon, equals and dash formats.
    Matcher matcher = INLINE_LABEL.matcher(line);

    if (matcher.matches()) {
        Label label = LABELS.get(normalizeLabel(matcher.group(1)));

        if (label != null) {
            return new ParsedLabel(label, clean(matcher.group(2)));
        }
    }

    // Preserve labels appearing on a separate line.
    Label exactLabel = LABELS.get(normalizeLabel(line));

    if (exactLabel != null) {
        return new ParsedLabel(exactLabel, null);
    }

    // Support PDFs where the label and value are separated by whitespace.
    for (String labelName : SORTED_LABEL_NAMES) {

        String labelRegex = String.join("\\s+",
                Arrays.stream(labelName.split(" "))
                        .map(Pattern::quote)
                        .toList());

        Pattern prefixPattern = Pattern.compile(
                "(?i)^\\s*" + labelRegex
                        + "(?:\\s*[:=]\\s*|\\s+-\\s+|\\s+)(.*)$"
        );

        Matcher prefixMatcher = prefixPattern.matcher(line);

        if (prefixMatcher.matches()) {
            return new ParsedLabel(
                    LABELS.get(labelName),
                    clean(prefixMatcher.group(1))
            );
        }
    }

    return null;
}

    private int nextNonEmptyLine(String[] lines, int start) {
        for (int i = start; i < lines.length; i++) {
            if (!lines[i].isBlank()) return i;
        }
        return -1;
    }

    private boolean isLegacyLabResult(String line) {
        ParsedLabel parsed = parseLabel(line);
        return parsed != null && parsed.label().kind() == LabelKind.LEGACY_LAB_RESULT;
    }

    private void addFact(List<ExtractedMedicalFact> facts, Label label, String value,
                     String source, int pageNumber) {
    String dosage = null;
    String frequency = null;

    if (value.length() > maxLength(label.category())) return;

    ExtractionCategory category = label.category();

    // An explicit negative surgery statement is context, not a surgery record.
    if (category == ExtractionCategory.SURGERY
            && EXPLICIT_NEGATIVE_SURGERY.matcher(value.strip()).matches()) {
        category = ExtractionCategory.OBSERVATION;
    }

    if (category == ExtractionCategory.BLOOD_GROUP) {
        value = normalizeBloodGroup(value);
        if (value == null) return;
    } else if (category == ExtractionCategory.MEDICATION) {
        MedicationDetails medication = medicationDetails(value);
        value = medication.name();
        dosage = medication.dosage();
        frequency = medication.frequency();
    }

    facts.add(new ExtractedMedicalFact(category, value, dosage, frequency,
            null, null, null, pageNumber, excerpt(source)));
}

    private int maxLength(ExtractionCategory category) {
        return switch (category) {
            case PATIENT_NAME, DOCTOR, HOSPITAL -> 180;
            case REPORT_DATE -> 100;
            default -> 500;
        };
    }

    private String normalizeBloodGroup(String value) {
        if ("unknown".equalsIgnoreCase(value)) return "Unknown";
        Matcher matcher = BLOOD_GROUP.matcher(value);
        if (!matcher.matches()) return null;
        String group = matcher.group(1).toUpperCase(Locale.ROOT);
        String sign = matcher.group(2).equalsIgnoreCase("positive") || matcher.group(2).equals("+") ? "+" : "-";
        return group + sign;
    }

    private void addLabResult(List<ExtractedMedicalFact> facts, LabResultBuilder labResult, int pageNumber) {
        if (labResult.testName == null || labResult.testName.length() > 100
                || tooLong(labResult.labValue, 120) || tooLong(labResult.unit, 24)
                || tooLong(labResult.referenceRange, 100)) return;
        facts.add(new ExtractedMedicalFact(ExtractionCategory.LAB_RESULT, labResult.testName, null, null,
                labResult.labValue, labResult.unit, labResult.referenceRange,
                pageNumber, excerpt(String.join("\n", labResult.sourceLines))));
    }

    private boolean tooLong(String value, int maxLength) {
        return value != null && value.length() > maxLength;
    }

    private String clean(String value) {
        if (value == null) return null;
        String cleaned = value.trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private String excerpt(String value) { return value.length() <= 1000 ? value : value.substring(0, 1000); }

    private MedicationDetails medicationDetails(String value) {
        String[] parts = value.split("\\s*[;|]\\s*");
        String name = clean(parts[0]);
        String dosage = null;
        String frequency = null;
        for (int i = 1; i < parts.length; i++) {
            Matcher detail = Pattern.compile("(?i)^\\s*(?:dose|dosage)\\s*[:=]\\s*(.{1,120})$").matcher(parts[i]);
            if (detail.matches()) dosage = clean(detail.group(1));
            Matcher schedule = Pattern.compile("(?i)^\\s*frequency\\s*[:=]\\s*(.{1,120})$").matcher(parts[i]);
            if (schedule.matches()) frequency = clean(schedule.group(1));
        }
        return new MedicationDetails(name, dosage, frequency);
    }

    private enum LabelKind {
        FACT, TEST_NAME, LAB_VALUE, UNIT, REFERENCE_RANGE, LEGACY_LAB_RESULT;

        private boolean isLabField() {
            return this == TEST_NAME || this == LAB_VALUE || this == UNIT || this == REFERENCE_RANGE;
        }
    }

    private record Label(LabelKind kind, ExtractionCategory category) { }
    private record ParsedLabel(Label label, String value) { }
    private record MedicationDetails(String name, String dosage, String frequency) { }

    private static final class LabResultBuilder {
        private String testName;
        private String labValue;
        private String unit;
        private String referenceRange;
        private final List<String> sourceLines = new ArrayList<>();

        private void set(LabelKind kind, String value, String source) {
            switch (kind) {
                case TEST_NAME -> testName = value;
                case LAB_VALUE -> labValue = value;
                case UNIT -> unit = value;
                case REFERENCE_RANGE -> referenceRange = value;
                default -> throw new IllegalArgumentException("Not a lab result field: " + kind);
            }
            sourceLines.add(source);
        }

    }

}
