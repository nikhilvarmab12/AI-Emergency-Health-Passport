package com.ehp.backend.documents.service;

import java.util.List;

public interface ExplicitLabelMedicalFactExtractor {
    List<ExtractedMedicalFact> extract(List<ExtractedPageText> pages);
}
