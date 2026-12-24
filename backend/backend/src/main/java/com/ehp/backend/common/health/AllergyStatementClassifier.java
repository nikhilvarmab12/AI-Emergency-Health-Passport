package com.ehp.backend.common.health;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AllergyStatementClassifier {
    private static final Pattern ALLERGY_LABEL = Pattern.compile(
            "(?i)^\\s*(?:known\\s+)?allerg(?:y|ies)(?:\\s+status)?\\s*[:=\\-]\\s*(.*?)\\s*$");
    private static final Pattern SUBSTANCE_SPECIFIC_NEGATIVE = Pattern.compile(
            "^(?:no\\s+(?:known\\s+)?allerg(?:y|ies)\\s+to\\s+[^,;.!?]+"
                    + "|not\\s+allergic\\s+to\\s+[^,;.!?]+"
                    + "|denies\\s+(?:(?:any\\s+)?allerg(?:y|ies)\\s+to\\s+[^,;.!?]+"
                    + "|[^,;.!?]+\\s+allerg(?:y|ies)))$");
    private static final Pattern AMBIGUOUS_NEGATIVE_STATEMENT = Pattern.compile(
            "^(?:no\\s+(?:known\\s+)?allerg(?:y|ies)\\b"
                    + "|not\\s+allergic\\b|denies\\b).+$");
    private static final Pattern AMBIGUOUS_STATUS_STATEMENT = Pattern.compile(
            "^(?=.*\\b(?:allerg(?:y|ies)|allergic)\\b)"
                    + "(?=.*\\b(?:no|not|denies|deny|denied|without|negative|free|absent|absence"
                    + "|excluded|unlikely|possible"
                    + "|possibly|suspected|suspect|likely|probable|questionable|cannot|can.t"
                    + "|unable|may|might|unconfirmed|ruled|rule)\\b).+$");
    private static final Pattern UNCERTAIN_STATEMENT = Pattern.compile(
            "^(?:(?:possible|suspected|likely|probable|questionable|unlikely)"
                    + "\\s+(?:allerg(?:y|ies)(?:\\s+to\\s+.+)?|.+\\s+allerg(?:y|ies)"
                    + "|allergic\\s+reaction(?:\\s+to\\s+.+)?)"
                    + "|cannot\\s+rule\\s+out\\s+(?:a\\s+)?allerg(?:y|ies)"
                    + "(?:\\s+to\\s+.+)?"
                    + "|(?:allerg(?:y|ies)\\s+to\\s+.+|.+\\s+allerg(?:y|ies))"
                    + "\\s+(?:(?:is\\s+)?(?:possible|suspected|likely|probable|questionable|unlikely)"
                    + "|cannot\\s+be\\s+ruled\\s+out))$");
    private static final Set<String> EXPLICIT_NEGATIVES = Set.of(
            "none known",
            "none",
            "nkda",
            "nka",
            "no allergy",
            "no allergies",
            "no known allergies",
            "no known allergy",
            "no allergies known",
            "no known drug allergy",
            "no known drug allergies",
            "denies allergy",
            "denies allergies"
    );
    private static final Set<String> UNKNOWN_STATEMENTS = Set.of(
            "unknown",
            "allergy status unknown",
            "allergies not documented"
    );

    private AllergyStatementClassifier() {
    }

    public static Classification classify(String value) {
        if (value == null || value.isBlank()) {
            return Classification.MISSING;
        }

        String normalized = normalize(value);
        if (normalized.isEmpty()) {
            return Classification.MISSING;
        }
        if (EXPLICIT_NEGATIVES.contains(normalized)) {
            return Classification.EXPLICIT_NONE_KNOWN;
        }
        if (UNKNOWN_STATEMENTS.contains(normalized)) {
            return Classification.UNKNOWN;
        }
        if (SUBSTANCE_SPECIFIC_NEGATIVE.matcher(normalized).matches()) {
            return Classification.SUBSTANCE_SPECIFIC_NEGATIVE;
        }
        if (UNCERTAIN_STATEMENT.matcher(normalized).matches()) {
            return Classification.UNCERTAIN;
        }
        if (AMBIGUOUS_NEGATIVE_STATEMENT.matcher(normalized).matches()) {
            return Classification.UNCERTAIN;
        }
        if (AMBIGUOUS_STATUS_STATEMENT.matcher(normalized).matches()) {
            return Classification.UNCERTAIN;
        }
        return Classification.VALUE;
    }

    public static Classification classifyDocumentStatement(String value) {
        if (value == null || value.isBlank()) {
            return Classification.MISSING;
        }

        Matcher matcher = ALLERGY_LABEL.matcher(value);
        return matcher.matches() ? classify(matcher.group(1)) : classify(value);
    }

    private static String normalize(String value) {
        return value.strip()
                .replaceAll("\\s+", " ")
                .replaceAll("[.!?,;:]+$", "")
                .strip()
                .toLowerCase(Locale.ROOT);
    }

    public enum Classification {
        MISSING,
        EXPLICIT_NONE_KNOWN,
        SUBSTANCE_SPECIFIC_NEGATIVE,
        UNKNOWN,
        UNCERTAIN,
        VALUE
    }
}
