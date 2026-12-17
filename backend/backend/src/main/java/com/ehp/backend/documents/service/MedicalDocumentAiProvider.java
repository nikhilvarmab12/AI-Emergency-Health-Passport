package com.ehp.backend.documents.service;

import java.util.List;
import java.util.Optional;

/** Provider boundary for a future explicitly configured AI service. */
public interface MedicalDocumentAiProvider {
    boolean isAvailable();
    String availabilityMessage();

    /**
     * Returns provider suggestions when a configured provider is enabled. Implementations must
     * preserve source locations and must never treat suggestions as approved patient records.
     */
    default Optional<List<ExtractedMedicalFact>> extract(List<ExtractedPageText> sourcePages) {
        return Optional.empty();
    }
}
