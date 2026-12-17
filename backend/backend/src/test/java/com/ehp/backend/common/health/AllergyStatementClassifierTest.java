package com.ehp.backend.common.health;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AllergyStatementClassifierTest {
    @Test
    void recognizesOnlyExplicitNegativePhrasesAfterNormalization() {
        for (String value : new String[] {
                "None known",
                "None",
                "NKDA",
                "NKA",
                "No allergies",
                "No known allergies",
                "No known allergy",
                "No allergies known",
                "No allergy",
                "No known drug allergies",
                "No known drug allergy",
                "Denies allergy",
                "Denies allergies",
                "  nO   kNoWn aLLeRgiEs.  ",
                "NO KNOWN ALLERGY!!!",
                "No known allergy?!",
                "  NO ALLERGIES?!  ",
                "  nKDA... "
        }) {
            assertEquals(
                    AllergyStatementClassifier.Classification.EXPLICIT_NONE_KNOWN,
                    AllergyStatementClassifier.classify(value),
                    value);
        }
    }

    @Test
    void keepsUnknownUnconfirmedAndMissingStatementsDistinct() {
        assertEquals(
                AllergyStatementClassifier.Classification.UNKNOWN,
                AllergyStatementClassifier.classify(" Allergy status UNKNOWN. "));
        assertEquals(
                AllergyStatementClassifier.Classification.UNKNOWN,
                AllergyStatementClassifier.classify("Allergies not documented."));
        assertEquals(
                AllergyStatementClassifier.Classification.UNCERTAIN,
                AllergyStatementClassifier.classify("Possible allergy."));
        assertEquals(
                AllergyStatementClassifier.Classification.UNCERTAIN,
                AllergyStatementClassifier.classify("Suspected allergy to penicillin."));
        for (String value : new String[] {
                "Likely allergy to penicillin",
                "Probable allergy",
                "Questionable allergy",
                "Cannot rule out allergy to penicillin",
                "Possible allergy to penicillin",
                "Suspected allergy",
                "Possible allergic reaction to peanuts",
                "Penicillin allergy cannot be ruled out",
                "Penicillin allergy is unlikely",
                "Unlikely allergy to penicillin",
                "No evidence of allergy to aspirin",
                "Patient denies a penicillin allergy",
                "Penicillin allergy possible",
                "Penicillin allergy absent"
        }) {
            assertEquals(
                    AllergyStatementClassifier.Classification.UNCERTAIN,
                    AllergyStatementClassifier.classify(value),
                    value);
        }
        assertEquals(
                AllergyStatementClassifier.Classification.MISSING,
                AllergyStatementClassifier.classify("  "));
        assertEquals(
                AllergyStatementClassifier.Classification.MISSING,
                AllergyStatementClassifier.classify(null));
    }

    @Test
    void distinguishesSubstanceSpecificNegativesFromGlobalNegativesAndValues() {
        for (String value : new String[] {
                "No known allergy to penicillin",
                "No allergy to aspirin.",
                "  NO   ALLERGY TO ASPIRIN?!  ",
                "Denies penicillin allergy",
                "Not allergic to aspirin"
        }) {
            assertEquals(
                    AllergyStatementClassifier.Classification.SUBSTANCE_SPECIFIC_NEGATIVE,
                    AllergyStatementClassifier.classify(value),
                    value);
        }

        assertEquals(
                AllergyStatementClassifier.Classification.VALUE,
                AllergyStatementClassifier.classify("Penicillin"));
        assertEquals(
                AllergyStatementClassifier.Classification.VALUE,
                AllergyStatementClassifier.classify("Peanut allergy"));
        assertEquals(
                AllergyStatementClassifier.Classification.VALUE,
                AllergyStatementClassifier.classify("Allergy to penicillin"));
        assertEquals(
                AllergyStatementClassifier.Classification.VALUE,
                AllergyStatementClassifier.classify("Rash after penicillin"));
        assertEquals(
                AllergyStatementClassifier.Classification.VALUE,
                AllergyStatementClassifier.classify("Anaphylaxis to peanuts"));
        assertEquals(
                AllergyStatementClassifier.Classification.UNCERTAIN,
                AllergyStatementClassifier.classify(
                        "No known allergy to penicillin, but hives after aspirin"));
        assertEquals(
                AllergyStatementClassifier.Classification.UNCERTAIN,
                AllergyStatementClassifier.classify("Unlikely trigger for allergy"));
    }

    @Test
    void doesNotTreatOtherAmbiguousOrActualAllergyValuesAsNegative() {
        for (String value : new String[] {
                "Allergy status unknown",
                "Allergies not documented",
                "Possible allergy",
                "Possible allergy to penicillin",
                "Suspected allergy",
                "Penicillin"
        }) {
            assertEquals(
                    value.startsWith("Possible") || value.startsWith("Suspected")
                            ? AllergyStatementClassifier.Classification.UNCERTAIN
                            : value.startsWith("Allergy") || value.startsWith("Allergies")
                                    ? AllergyStatementClassifier.Classification.UNKNOWN
                                    : AllergyStatementClassifier.Classification.VALUE,
                    AllergyStatementClassifier.classify(value),
                    value);
        }
    }

    @Test
    void recognizesAnExplicitNegativeInALabeledSourceExcerpt() {
        assertEquals(
                AllergyStatementClassifier.Classification.EXPLICIT_NONE_KNOWN,
                AllergyStatementClassifier.classifyDocumentStatement(
                        "Allergies: No known allergies."));
        assertEquals(
                AllergyStatementClassifier.Classification.SUBSTANCE_SPECIFIC_NEGATIVE,
                AllergyStatementClassifier.classifyDocumentStatement(
                        "Allergy: No known allergy to penicillin."));
        assertEquals(
                AllergyStatementClassifier.Classification.UNKNOWN,
                AllergyStatementClassifier.classifyDocumentStatement(
                        "Allergy status: Unknown."));
    }
}
