package com.ehp.backend.documents.controller;

import com.ehp.backend.documents.dto.ApproveDocumentExtractionsRequest;
import com.ehp.backend.documents.dto.PatientDocumentExtractionResponse;
import com.ehp.backend.documents.dto.PatientDocumentResponse;
import com.ehp.backend.documents.dto.RejectDocumentExtractionsRequest;
import com.ehp.backend.documents.dto.UpdateDocumentExtractionRequest;
import com.ehp.backend.documents.entity.PatientDocumentCategory;
import com.ehp.backend.documents.service.PatientDocumentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/patients/documents")
@RequiredArgsConstructor
public class PatientDocumentController {
    private final PatientDocumentService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PatientDocumentResponse> upload(
            Authentication authentication,
            @RequestParam("file") MultipartFile file,
            @RequestParam("category") PatientDocumentCategory category,
            @RequestParam(value = "description", required = false) String description) throws IOException {
        return ResponseEntity.status(201).body(service.upload(authentication.getName(), file, category, description));
    }

    @GetMapping
    public List<PatientDocumentResponse> list(Authentication authentication) {
        return service.list(authentication.getName());
    }

    @GetMapping("/{documentId}")
    public PatientDocumentResponse get(Authentication authentication, @PathVariable Long documentId) {
        return service.get(authentication.getName(), documentId);
    }

    @GetMapping("/{documentId}/content")
    public ResponseEntity<Resource> content(Authentication authentication, @PathVariable Long documentId) throws IOException {
        PatientDocumentService.StoredDocumentFile file = service.getFile(authentication.getName(), documentId);
        FileSystemResource resource = new FileSystemResource(file.path());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(resource.contentLength())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.originalFilename(), StandardCharsets.UTF_8).build().toString())
                .body(resource);
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Void> delete(Authentication authentication, @PathVariable Long documentId) throws IOException {
        service.delete(authentication.getName(), documentId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{documentId}/extract")
    public PatientDocumentResponse extract(Authentication authentication, @PathVariable Long documentId) {
        return service.extract(authentication.getName(), documentId);
    }

    @GetMapping("/{documentId}/extractions")
    public List<PatientDocumentExtractionResponse> extractions(Authentication authentication,
                                                               @PathVariable Long documentId) {
        return service.listExtractions(authentication.getName(), documentId);
    }

    @PatchMapping("/{documentId}/extractions/{extractionId}")
    public PatientDocumentExtractionResponse updateExtraction(Authentication authentication,
            @PathVariable Long documentId, @PathVariable Long extractionId,
            @Valid @RequestBody UpdateDocumentExtractionRequest request) {
        return service.updateExtraction(authentication.getName(), documentId, extractionId, request);
    }

    @PostMapping("/{documentId}/approve")
    public List<PatientDocumentExtractionResponse> approve(Authentication authentication,
            @PathVariable Long documentId, @Valid @RequestBody ApproveDocumentExtractionsRequest request) {
        return service.approve(authentication.getName(), documentId, request.getExtractionIds());
    }

    @PostMapping("/{documentId}/reject")
    public List<PatientDocumentExtractionResponse> reject(Authentication authentication,
            @PathVariable Long documentId, @Valid @RequestBody RejectDocumentExtractionsRequest request) {
        return service.reject(authentication.getName(), documentId, request.getExtractionIds());
    }
}
