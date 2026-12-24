package com.ehp.backend.documents.service;

import com.ehp.backend.documents.dto.PatientDocumentExtractionResponse;
import com.ehp.backend.documents.dto.PatientDocumentResponse;
import com.ehp.backend.documents.dto.UpdateDocumentExtractionRequest;
import com.ehp.backend.documents.entity.PatientDocumentCategory;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface PatientDocumentService {
    PatientDocumentResponse upload(String email, MultipartFile file, PatientDocumentCategory category,
                                   String description) throws IOException;
    List<PatientDocumentResponse> list(String email);
    PatientDocumentResponse get(String email, Long documentId);
    StoredDocumentFile getFile(String email, Long documentId);
    PatientDocumentResponse extract(String email, Long documentId);
    List<PatientDocumentExtractionResponse> listExtractions(String email, Long documentId);
    PatientDocumentExtractionResponse updateExtraction(String email, Long documentId, Long extractionId,
                                                        UpdateDocumentExtractionRequest request);
    List<PatientDocumentExtractionResponse> approve(String email, Long documentId, List<Long> extractionIds);
    List<PatientDocumentExtractionResponse> reject(String email, Long documentId, List<Long> extractionIds);
    void delete(String email, Long documentId) throws IOException;

    record StoredDocumentFile(Path path, String contentType, String originalFilename) { }
}
