package com.ehp.backend.documents.service;

import com.ehp.backend.documents.entity.ExtractionCategory;

public record ExtractedMedicalFact(
        ExtractionCategory category,
        String value,
        String dosage,
        String frequency,
        String labValue,
        String unit,
        String referenceRange,
        int sourcePage,
        String sourceText) { }
