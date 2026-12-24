package com.ehp.backend.documents.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface MedicalDocumentTextExtractor {
    List<ExtractedPageText> extract(Path path, String contentType) throws IOException;
}
