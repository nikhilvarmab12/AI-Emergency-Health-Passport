package com.ehp.backend.documents.service.impl;

import com.ehp.backend.documents.entity.ExtractionCategory;
import com.ehp.backend.documents.service.ExtractedPageText;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleBasedExplicitLabelMedicalFactExtractorTest {
    private final RuleBasedExplicitLabelMedicalFactExtractor extractor = new RuleBasedExplicitLabelMedicalFactExtractor();

    @Test
    void extractsInlineAliasesAndKeepsExistingMedicationDetails() {
        var facts = extractor.extract(List.of(new ExtractedPageText(2,
                "Blood Type: AB-\nKnown Allergy: Penicillin\nCurrent Medication: Metformin; dosage: 500 mg; frequency: twice daily\n"
                        + "Chronic Condition: Asthma\nPast Surgery: Appendectomy\nPatient Name: Sam Example")));

        assertEquals(6, facts.size());
        assertEquals(ExtractionCategory.BLOOD_GROUP, facts.get(0).category());
        assertEquals("AB-", facts.get(0).value());
        assertEquals("Penicillin", facts.get(1).value());
        assertEquals(ExtractionCategory.MEDICATION, facts.get(2).category());
        assertEquals("Metformin", facts.get(2).value());
        assertEquals("500 mg", facts.get(2).dosage());
        assertEquals("twice daily", facts.get(2).frequency());
        assertEquals(ExtractionCategory.CONDITION, facts.get(3).category());
        assertEquals(ExtractionCategory.SURGERY, facts.get(4).category());
        assertEquals(ExtractionCategory.PATIENT_NAME, facts.get(5).category());
        assertEquals("Sam Example", facts.get(5).value());
        assertEquals(2, facts.get(5).sourcePage());
    }

    @Test
    void extractsSeparateLineLabelsAndCombinesExplicitLabFields() {
        var facts = extractor.extract(List.of(new ExtractedPageText(3,
                "Patient Name\nTaylor Sample\n\nBlood Group\nO positive (O+)\n"
                        + "Allergies\nLatex\nMedication\nInhaler; dose: 2 puffs; frequency: as needed\n"
                        + "Condition\nAsthma\nSurgical History\nTonsillectomy\n"
                        + "Test Name\nHemoglobin\nLab Value\n12.5\nUnit\ng/dL\nReference Range\n12-16")));

        assertEquals(7, facts.size());
        var bloodGroup = facts.get(1);
        assertEquals(ExtractionCategory.BLOOD_GROUP, bloodGroup.category());
        assertEquals("O+", bloodGroup.value());
        assertEquals("Blood Group\nO positive (O+)", bloodGroup.sourceText());
        assertEquals(3, bloodGroup.sourcePage());

        var medication = facts.get(3);
        assertEquals("Inhaler", medication.value());
        assertEquals("2 puffs", medication.dosage());
        assertEquals("as needed", medication.frequency());

        var lab = facts.get(6);
        assertEquals(ExtractionCategory.LAB_RESULT, lab.category());
        assertEquals("Hemoglobin", lab.value());
        assertEquals("12.5", lab.labValue());
        assertEquals("g/dL", lab.unit());
        assertEquals("12-16", lab.referenceRange());
        assertEquals(3, lab.sourcePage());
        assertEquals("Test Name\nHemoglobin\nLab Value\n12.5\nUnit\ng/dL\nReference Range\n12-16", lab.sourceText());
    }

    @Test
    void normalizesEveryExplicitAboPositiveAndNegativeGroup() {
        var facts = extractor.extract(List.of(new ExtractedPageText(1,
                "Blood Group: A positive (A+)\nBlood Group: A negative (A-)\n"
                        + "Blood Group: B positive (B+)\nBlood Group: B negative (B-)\n"
                        + "Blood Group: AB positive (AB+)\nBlood Group: AB negative (AB-)\n"
                        + "Blood Group: O positive (O+)\nBlood Group: O negative (O-)")));

        assertEquals(List.of("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"),
                facts.stream().map(fact -> fact.value()).toList());
    }

    @Test
    void doesNotUseAnotherRecognizedLabelAsAValueAndIgnoresMissingValues() {
        var facts = extractor.extract(List.of(new ExtractedPageText(1,
                "Blood Group\nAllergy\n\nMedication:\nCondition\nTest Name\nLab Value\nUnit\nReference Range")));

        assertTrue(facts.isEmpty());
    }

    @Test
    void ignoresUnsupportedLabelsAndUnlabeledClinicalText() {
        var facts = extractor.extract(List.of(new ExtractedPageText(1,
                "Unsupported Medical Field: confidential\nThe patient may have diabetes. Glucose was 180 mg/dL.")));

        assertTrue(facts.isEmpty());
    }

    @Test
    void preservesLegacyInlineLabResultParsing() {
        var facts = extractor.extract(List.of(new ExtractedPageText(1,
                "Lab result: Hemoglobin = 12.5 g/dL (reference range: 12-16)")));

        assertEquals(1, facts.size());
        assertEquals(ExtractionCategory.LAB_RESULT, facts.get(0).category());
        assertEquals("Hemoglobin", facts.get(0).value());
        assertEquals("12.5", facts.get(0).labValue());
        assertEquals("g/dL", facts.get(0).unit());
        assertEquals("12-16", facts.get(0).referenceRange());
    }

    @Test
    void rejectsUnsupportedBloodGroupValuesInsteadOfGuessing() {
        var facts = extractor.extract(List.of(new ExtractedPageText(1,
                "Blood Group: O positive, probably")));

        assertTrue(facts.isEmpty());
    }

    @Test
    void onlyExtractsExplicitlyLabeledValuesAndPreservesSourcePageAndText() {
        var facts = extractor.extract(List.of(new ExtractedPageText(2,
                "Patient name: Sam Example\nAllergy: Penicillin\nChronic condition: Asthma\nUnlabeled value: 12.5\n")));

        assertEquals(3, facts.size());
        assertEquals(ExtractionCategory.PATIENT_NAME, facts.get(0).category());
        assertEquals("Penicillin", facts.get(1).value());
        assertEquals(2, facts.get(1).sourcePage());
        assertEquals("Allergy: Penicillin", facts.get(1).sourceText());
        assertFalse(facts.stream().anyMatch(fact -> fact.value().contains("12.5")));
        assertNull(facts.get(1).labValue());
    }
    @Test
void extractsWhitespaceSeparatedLabelsFromPdfText() {
    var facts = extractor.extract(List.of(new ExtractedPageText(1,
            "Patient Name Alex Sample\n"
                    + "Blood Group O positive (O+)\n"
                    + "Known Allergy Penicillin (fictional test value)\n"
                    + "Chronic Condition Asthma (fictional test value)\n"
                    + "Current Medication Salbutamol inhaler (fictional test value)\n"
                    + "Past Surgery None reported in this sample\n"
                    + "Test Name Hemoglobin\n"
                    + "Lab Value 14.2\n"
                    + "Unit g/dL\n"
                    + "Reference Range 13.0-17.0 g/dL")));

    assertEquals(7, facts.size());

    assertEquals(ExtractionCategory.PATIENT_NAME, facts.get(0).category());
    assertEquals("Alex Sample", facts.get(0).value());

    assertEquals(ExtractionCategory.BLOOD_GROUP, facts.get(1).category());
    assertEquals("O+", facts.get(1).value());

    assertEquals(ExtractionCategory.ALLERGY, facts.get(2).category());
    assertEquals("Penicillin (fictional test value)", facts.get(2).value());

    assertEquals(ExtractionCategory.CONDITION, facts.get(3).category());
    assertEquals("Asthma (fictional test value)", facts.get(3).value());

    assertEquals(ExtractionCategory.MEDICATION, facts.get(4).category());
    assertEquals("Salbutamol inhaler (fictional test value)", facts.get(4).value());

    assertEquals(ExtractionCategory.OBSERVATION, facts.get(5).category());
    assertEquals("None reported in this sample", facts.get(5).value());
    assertEquals(1, facts.get(5).sourcePage());
    assertTrue(facts.get(5).sourceText().contains("Past Surgery"));

    assertEquals(ExtractionCategory.LAB_RESULT, facts.get(6).category());
    assertEquals("Hemoglobin", facts.get(6).value());
    assertEquals("14.2", facts.get(6).labValue());
    assertEquals("g/dL", facts.get(6).unit());
    assertEquals("13.0-17.0 g/dL", facts.get(6).referenceRange());
}
@Test
void classifiesExplicitNegativeSurgeryStatementsAsObservations() {
    var facts = extractor.extract(List.of(new ExtractedPageText(1,
            "Past Surgery: No previous surgery\n"
                    + "Surgical History: No known surgical history\n"
                    + "Procedures: Never underwent any surgery")));

    assertEquals(3, facts.size());

    for (var fact : facts) {
        assertEquals(ExtractionCategory.OBSERVATION, fact.category());
    }

    assertEquals("No previous surgery", facts.get(0).value());
    assertEquals("No known surgical history", facts.get(1).value());
    assertEquals("Never underwent any surgery", facts.get(2).value());
}

@Test
void keepsPositiveSurgeryAndIgnoresMissingSurgeryValues() {
    var facts = extractor.extract(List.of(new ExtractedPageText(1,
            "Past Surgery: Appendectomy\n"
                    + "Surgical History:\n"
                    + "Procedures:")));

    assertEquals(1, facts.size());
    assertEquals(ExtractionCategory.SURGERY, facts.get(0).category());
    assertEquals("Appendectomy", facts.get(0).value());
}
}
