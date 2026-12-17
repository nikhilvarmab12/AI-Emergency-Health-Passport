package com.ehp.backend.documents.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.common.health.AllergyStatementClassifier;
import com.ehp.backend.documents.dto.PatientDocumentExtractionResponse;
import com.ehp.backend.documents.dto.PatientDocumentResponse;
import com.ehp.backend.documents.dto.UpdateDocumentExtractionRequest;
import com.ehp.backend.documents.entity.*;
import com.ehp.backend.documents.repository.PatientDocumentExtractionRepository;
import com.ehp.backend.documents.repository.PatientDocumentRepository;
import com.ehp.backend.documents.service.*;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PatientDocumentServiceImpl implements PatientDocumentService {
    private static final Logger logger = LoggerFactory.getLogger(PatientDocumentServiceImpl.class);
    private static final int MAX_DOCUMENTS_PER_PATIENT = 50;

    private final PatientDocumentRepository documents;
    private final PatientDocumentExtractionRepository extractions;
    private final UserRepository users;
    private final PatientHealthRecordRepository healthRecords;
    private final PatientHealthProfileRepository profiles;
    private final DocumentFileValidator validator;
    private final PrivateDocumentStorage storage;
    private final MedicalDocumentTextExtractor textExtractor;
    private final ExplicitLabelMedicalFactExtractor factExtractor;
    private final MedicalDocumentAiProvider aiProvider;

    @Value("${documents.max-file-bytes:10485760}")
    private long maxFileBytes;

    @Override
    @Transactional
    public PatientDocumentResponse upload(String email, MultipartFile file,
                                         PatientDocumentCategory category, String description) throws IOException {
        User patient = owner(email);
        if (category == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a document category.");
        if (documents.countByPatientId(patient.getId()) >= MAX_DOCUMENTS_PER_PATIENT) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "The document limit for this account has been reached.");
        }
        DocumentFileValidator.ValidatedDocument valid = validator.validate(file, maxFileBytes);
        String cleanDescription = description == null || description.isBlank() ? null : description.trim();
        if (cleanDescription != null && cleanDescription.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description must be 500 characters or fewer.");
        }

        String storageKey = storage.store(valid.content(), valid.extension());
        boolean rollbackCleanupRegistered = registerStorageCleanup(storageKey, false);
        try {
            PatientDocument document = PatientDocument.builder()
                    .patient(patient)
                    .originalFilename(valid.originalFilename())
                    .storageKey(storageKey)
                    .contentType(valid.contentType())
                    .sizeBytes(valid.content().length)
                    .sha256(sha256(valid.content()))
                    .category(category)
                    .description(cleanDescription)
                    .status(PatientDocumentStatus.UPLOADED)
                    .build();
            return toResponse(documents.save(document));
        } catch (RuntimeException ex) {
            if (!rollbackCleanupRegistered) {
                deleteAfterFailedUpload(storageKey, ex);
            }
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PatientDocumentResponse> list(String email) {
        User patient = owner(email);
        return documents.findByPatientIdOrderByCreatedAtDesc(patient.getId()).stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PatientDocumentResponse get(String email, Long documentId) {
        return toResponse(ownedDocument(email, documentId));
    }

    @Override
    @Transactional(readOnly = true)
    public StoredDocumentFile getFile(String email, Long documentId) {
        PatientDocument document = ownedDocument(email, documentId);
        Path path = storage.resolve(document.getStorageKey());
        if (!Files.isRegularFile(path)) throw new ResourceNotFoundException("Document file not found");
        return new StoredDocumentFile(path, document.getContentType(), document.getOriginalFilename());
    }

    @Override
    @Transactional
    public PatientDocumentResponse extract(String email, Long documentId) {
        PatientDocument document = ownedDocument(email, documentId);
        if (document.getStatus() == PatientDocumentStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Approved document extractions cannot be replaced.");
        }
        if (document.getStatus() == PatientDocumentStatus.REVIEW_REQUIRED
                || document.getStatus() == PatientDocumentStatus.EXTRACTED) {
            return toResponse(document);
        }

        document.setStatus(PatientDocumentStatus.PROCESSING);
        document.setProcessingMessage(null);
        documents.saveAndFlush(document);
        List<ExtractedMedicalFact> facts;
        try {
            List<ExtractedPageText> pages = textExtractor.extract(
                    storage.resolve(document.getStorageKey()), document.getContentType());
            facts = aiProvider.extract(pages).orElseGet(() -> factExtractor.extract(pages));
        } catch (ResponseStatusException ex) {
            document.setStatus(PatientDocumentStatus.FAILED);
            document.setProcessingMessage(safeProcessingMessage(ex));
            return toResponse(documents.save(document));
        } catch (IOException ex) {
            document.setStatus(PatientDocumentStatus.FAILED);
            document.setProcessingMessage("The document could not be processed. Check its format and try again.");
            return toResponse(documents.save(document));
        }

        List<PatientDocumentExtraction> rows = new ArrayList<>();
        for (ExtractedMedicalFact fact : facts) {
            String allergyReviewLabel = allergyReviewLabel(
                    fact.category(), fact.value(), fact.sourceText());
            PatientDocumentExtraction row = PatientDocumentExtraction.builder()
                    .document(document)
                    .category(fact.category())
                    .extractedValue(fact.value())
                    .dosage(fact.dosage())
                    .frequency(fact.frequency())
                    .labValue(fact.labValue())
                    .unit(fact.unit())
                    .referenceRange(fact.referenceRange())
                    .sourcePage(fact.sourcePage())
                    .sourceText(fact.sourceText())
                    .confidenceLabel(isExplicitNegativeSurgeryFact(fact)
                            ? "EXPLICIT_NEGATIVE_REQUIRES_REVIEW"
                            : allergyReviewLabel != null
                                    ? allergyReviewLabel
                                    : aiProvider.isAvailable()
                                            ? "AI_SUGGESTION_REQUIRES_REVIEW"
                                            : "EXPLICIT_LABEL_MATCH")
                    .status(ExtractionReviewStatus.PENDING)
                    .build();

            row.setWarning(isExplicitNegativeSurgeryFact(fact)
                    ? explicitNegativeSurgeryWarning()
                    : allergyReviewLabel == null
                            ? conflictWarning(document.getPatient(), row)
                            : allergyStatementWarning(
                            allergyClassification(
                                    fact.category(), fact.value(), fact.sourceText())));
            rows.add(row);
        }
        extractions.saveAll(rows);
        document.setStatus(facts.isEmpty() ? PatientDocumentStatus.EXTRACTED : PatientDocumentStatus.REVIEW_REQUIRED);
        document.setProcessingMessage(facts.isEmpty()
                ? "No supported, explicitly labeled facts were found. Nothing was saved to your health record."
                : "Local text extraction found review suggestions. These are not diagnoses and have not been saved.");
        return toResponse(documents.save(document));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PatientDocumentExtractionResponse> listExtractions(String email, Long documentId) {
        User patient = owner(email);
        ownedDocument(patient, documentId);
        return extractions.findOwnedByDocument(documentId, patient.getId()).stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public PatientDocumentExtractionResponse updateExtraction(String email, Long documentId, Long extractionId,
                                                               UpdateDocumentExtractionRequest request) {
        User patient = owner(email);
        PatientDocument document = ownedDocument(patient, documentId);
        PatientDocumentExtraction extraction = ownedExtraction(documentId, extractionId, patient.getId());
        if (extraction.getStatus() == ExtractionReviewStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Approved information cannot be edited here.");
        }
        if (isReviewOnlyAllergyExtraction(extraction)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Unknown, unconfirmed, or explicitly negative allergy statements cannot be edited into positive records.");
        }
        extraction.setExtractedValue(request.getExtractedValue().trim());
        extraction.setDosage(clean(request.getDosage()));
        extraction.setFrequency(clean(request.getFrequency()));
        extraction.setLabValue(clean(request.getLabValue()));
        extraction.setUnit(clean(request.getUnit()));
        extraction.setReferenceRange(clean(request.getReferenceRange()));
        extraction.setStatus(ExtractionReviewStatus.PENDING);
        AllergyStatementClassifier.Classification allergyClassification =
                allergyClassification(extraction.getCategory(),
                        extraction.getExtractedValue(), extraction.getSourceText());
        String allergyReviewLabel = allergyReviewLabel(extraction.getCategory(),
                extraction.getExtractedValue(), extraction.getSourceText());
        if (allergyReviewLabel != null) {
            extraction.setConfidenceLabel(allergyReviewLabel);
        }
        extraction.setWarning(allergyReviewLabel == null
                ? isExplicitNegativeSurgeryExtraction(extraction)
                        ? explicitNegativeSurgeryWarning()
                        : conflictWarning(patient, extraction)
                : allergyStatementWarning(allergyClassification));
        document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);
        documents.save(document);
        return toResponse(extractions.save(extraction));
    }

    @Override
    @Transactional
    public List<PatientDocumentExtractionResponse> approve(String email, Long documentId, List<Long> extractionIds) {
        User patient = owner(email);
        PatientDocument document = ownedDocument(patient, documentId);
        if (extractionIds == null || extractionIds.isEmpty() || extractionIds.size() > 100
                || extractionIds.stream().distinct().count() != extractionIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select valid extraction items to approve.");
        }
        List<PatientDocumentExtractionResponse> result = new ArrayList<>();
        for (Long id : extractionIds) {
            PatientDocumentExtraction extraction = ownedExtraction(documentId, id, patient.getId());
            if (extraction.getStatus() != ExtractionReviewStatus.PENDING
                    && extraction.getStatus() != ExtractionReviewStatus.NEEDS_REVIEW) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending review items can be approved.");
            }
            if (isExplicitNegativeSurgeryExtraction(extraction)) {
                extraction.setStatus(ExtractionReviewStatus.NEEDS_REVIEW);
                extraction.setWarning(explicitNegativeSurgeryWarning());
            } else if (isReviewOnlyAllergyExtraction(extraction)) {
                extraction.setStatus(ExtractionReviewStatus.NEEDS_REVIEW);
                String reviewLabel = allergyReviewLabel(
                        extraction.getCategory(), extraction.getExtractedValue(),
                        extraction.getSourceText());
                if (reviewLabel != null) {
                    extraction.setConfidenceLabel(reviewLabel);
                }
                extraction.setWarning(allergyStatementWarning(
                        allergyClassification(extraction.getCategory(),
                                extraction.getExtractedValue(), extraction.getSourceText())));
            } else if (!applyApprovedFact(patient, document, extraction)) {
                extraction.setStatus(ExtractionReviewStatus.NEEDS_REVIEW);
                extraction.setWarning("This item is shown for context and does not map to an existing health record field. It was not saved.");
            }
            result.add(toResponse(extractions.save(extraction)));
        }
        updateDocumentStatus(document);
        documents.save(document);
        return result;
    }

    @Override
    @Transactional
    public List<PatientDocumentExtractionResponse> reject(String email, Long documentId, List<Long> extractionIds) {
        User patient = owner(email);
        PatientDocument document = ownedDocument(patient, documentId);
        if (extractionIds == null || extractionIds.isEmpty() || extractionIds.size() > 100
                || extractionIds.stream().distinct().count() != extractionIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select valid extraction items to reject.");
        }
        List<PatientDocumentExtractionResponse> result = new ArrayList<>();
        for (Long id : extractionIds) {
            PatientDocumentExtraction extraction = ownedExtraction(documentId, id, patient.getId());
            if (extraction.getStatus() == ExtractionReviewStatus.APPROVED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Approved information cannot be rejected here.");
            }
            extraction.setStatus(ExtractionReviewStatus.REJECTED);
            result.add(toResponse(extractions.save(extraction)));
        }
        updateDocumentStatus(document);
        documents.save(document);
        return result;
    }

    @Override
    @Transactional
    public void delete(String email, Long documentId) throws IOException {
        User patient = owner(email);
        PatientDocument document = ownedDocument(patient, documentId);
        for (PatientHealthRecord record : healthRecords.findBySourceDocumentId(documentId)) {
            if (!record.getUser().getId().equals(patient.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Document linkage does not match its owner.");
            }
            record.setSourceDocumentId(null);
        }
        profiles.findByBloodGroupSourceDocumentId(documentId).ifPresent(profile -> {
            if (!profile.getUser().getId().equals(patient.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Document linkage does not match its owner.");
            }
            profile.setBloodGroupSourceDocumentId(null);
            profiles.save(profile);
        });
        List<PatientDocumentExtraction> rows = extractions.findOwnedByDocument(documentId, patient.getId());
        extractions.deleteAll(rows);
        documents.delete(document);
        if (!registerStorageCleanup(document.getStorageKey(), true)) {
            storage.delete(document.getStorageKey());
        }
    }

    private boolean applyApprovedFact(User patient, PatientDocument document, PatientDocumentExtraction extraction) {
        ExtractionCategory category = extraction.getCategory();
        if (category == ExtractionCategory.BLOOD_GROUP) {
            PatientHealthProfile profile = profiles.findByUserId(patient.getId())
                    .orElseGet(() -> PatientHealthProfile.builder().user(patient).build());
            String existingBloodGroup = profile.getBloodGroup();
            if (existingBloodGroup != null && !existingBloodGroup.isBlank()
                    && !existingBloodGroup.equalsIgnoreCase(extraction.getExtractedValue().trim())) {
                extraction.setStatus(ExtractionReviewStatus.NEEDS_REVIEW);
                extraction.setWarning("This differs from your saved blood group. Update the profile field first if you want to replace it, then review this document item again.");
                return true;
            }
            profile.setBloodGroup(extraction.getExtractedValue().trim());
            profile.setBloodGroupSourceDocumentId(document.getId());
            profiles.save(profile);
            extraction.setStatus(ExtractionReviewStatus.APPROVED);
            extraction.setWarning(null);
            return true;
        }
        if (category != ExtractionCategory.ALLERGY && category != ExtractionCategory.MEDICATION
                && category != ExtractionCategory.CONDITION && category != ExtractionCategory.SURGERY
                && category != ExtractionCategory.LAB_RESULT) return false;

        String recordCategory = category.name();
        if (healthRecords.existsByUserIdAndCategoryIgnoreCaseAndNameIgnoreCase(
                patient.getId(), recordCategory, extraction.getExtractedValue().trim())) {
            extraction.setStatus(ExtractionReviewStatus.NEEDS_REVIEW);
            extraction.setWarning("A similar saved record already exists. Edit this item or review Health History before approving it.");
            return true;
        }
        PatientHealthRecord record = new PatientHealthRecord();
        record.setUser(patient);
        record.setCategory(recordCategory);
        record.setName(extraction.getExtractedValue().trim());
        record.setDescription(extraction.getSourceText());
        record.setDosage(extraction.getDosage());
        record.setFrequency(extraction.getFrequency());
        record.setLabValue(extraction.getLabValue());
        record.setUnit(extraction.getUnit());
        record.setReferenceRange(extraction.getReferenceRange());
        record.setSource("DOCUMENT_APPROVED");
        record.setSourceDocumentId(document.getId());
        healthRecords.save(record);
        extraction.setPatientRecord(record);
        extraction.setStatus(ExtractionReviewStatus.APPROVED);
        extraction.setWarning(null);
        return true;
    }
    private boolean isExplicitNegativeSurgeryFact(ExtractedMedicalFact fact) {
    if (fact.category() != ExtractionCategory.OBSERVATION
            || fact.sourceText() == null) {
        return false;
    }

    return fact.sourceText().matches(
            "(?is)^\\s*(?:past\\s+surgery|surgical\\s+history|surgery|surgeries|procedures)\\b.*"
    );
}

private boolean isExplicitNegativeSurgeryExtraction(
        PatientDocumentExtraction extraction) {
    return "EXPLICIT_NEGATIVE_REQUIRES_REVIEW"
            .equals(extraction.getConfidenceLabel());
}

    private String allergyReviewLabel(
            ExtractionCategory category,
            String value,
            String sourceText
    ) {
        if (category != ExtractionCategory.ALLERGY) {
            return null;
        }

        return switch (allergyClassification(category, value, sourceText)) {
            case EXPLICIT_NONE_KNOWN -> "ALLERGY_NEGATIVE_REQUIRES_REVIEW";
            case SUBSTANCE_SPECIFIC_NEGATIVE ->
                    "ALLERGY_SUBSTANCE_SPECIFIC_NEGATIVE_REQUIRES_REVIEW";
            case UNKNOWN, MISSING -> "ALLERGY_UNKNOWN_REQUIRES_REVIEW";
            case UNCERTAIN -> "ALLERGY_UNCERTAIN_REQUIRES_REVIEW";
            case VALUE -> null;
        };
    }

    private AllergyStatementClassifier.Classification allergyClassification(
            ExtractionCategory category,
            String value,
            String sourceText
    ) {
        if (category != ExtractionCategory.ALLERGY) {
            return AllergyStatementClassifier.Classification.VALUE;
        }

        AllergyStatementClassifier.Classification valueClassification =
                AllergyStatementClassifier.classify(value);
        if (valueClassification != AllergyStatementClassifier.Classification.VALUE
                || sourceText == null || sourceText.isBlank()) {
            return valueClassification;
        }

        AllergyStatementClassifier.Classification sourceClassification =
                AllergyStatementClassifier.classifyDocumentStatement(sourceText);
        return sourceClassification == AllergyStatementClassifier.Classification.VALUE
                ? valueClassification
                : sourceClassification;
    }

    private boolean isReviewOnlyAllergyExtraction(PatientDocumentExtraction extraction) {
        return extraction.getCategory() == ExtractionCategory.ALLERGY
                && (allergyReviewLabel(
                        extraction.getCategory(), extraction.getExtractedValue(),
                        extraction.getSourceText()) != null
                        || extraction.getConfidenceLabel() != null
                        && extraction.getConfidenceLabel().startsWith("ALLERGY_"));
    }

    private String allergyStatementWarning(
            AllergyStatementClassifier.Classification classification
    ) {
        return switch (classification) {
            case EXPLICIT_NONE_KNOWN ->
                    "The document explicitly states no known allergies. This is not a positive allergy and cannot be saved as one; reject it or leave it unapproved for reference.";
            case SUBSTANCE_SPECIFIC_NEGATIVE ->
                    "The document says there is no known allergy to a specific substance. This does not establish overall allergy status and cannot be saved as a positive allergy; reject it or leave it unapproved for reference.";
            case UNKNOWN ->
                    "The document marks allergy information as unknown or not documented. This neither confirms nor rules out an allergy; reject it or leave it unapproved for reference.";
            case UNCERTAIN ->
                    "The document describes an uncertain or unconfirmed allergy statement and cannot be saved as a positive allergy; reject it or leave it unapproved for reference.";
            case MISSING ->
                    "No allergy value is recorded. This cannot be approved as a positive allergy; reject it or leave it unapproved for reference.";
            case VALUE -> null;
        };
    }

private String explicitNegativeSurgeryWarning() {
    return "The document explicitly reports no previous surgery. "
            + "This is contextual information, not a surgery record, "
            + "and cannot be saved as one.";
}
    private String conflictWarning(User patient, PatientDocumentExtraction extraction) {
        ExtractionCategory category = extraction.getCategory();
        if (category == ExtractionCategory.BLOOD_GROUP) {
            return profiles.findByUserId(patient.getId()).map(PatientHealthProfile::getBloodGroup)
                    .filter(value -> value != null && !value.isBlank()
                            && !value.equalsIgnoreCase(extraction.getExtractedValue().trim()))
                    .map(value -> "This differs from the blood group in your profile. Confirm the document and your selection before approval.")
                    .orElse(null);
        }
        if (category == ExtractionCategory.ALLERGY || category == ExtractionCategory.MEDICATION
                || category == ExtractionCategory.CONDITION || category == ExtractionCategory.SURGERY
                || category == ExtractionCategory.LAB_RESULT) {
            if (healthRecords.existsByUserIdAndCategoryIgnoreCaseAndNameIgnoreCase(
                    patient.getId(), category.name(), extraction.getExtractedValue().trim())) {
                return "A similar saved record already exists. Review Health History before approving this item.";
            }
        }
        return null;
    }

    private void updateDocumentStatus(PatientDocument document) {
        List<PatientDocumentExtraction> rows = extractions.findOwnedByDocument(document.getId(), document.getPatient().getId());
        boolean unresolved = rows.stream().anyMatch(row -> row.getStatus() == ExtractionReviewStatus.PENDING
                || row.getStatus() == ExtractionReviewStatus.NEEDS_REVIEW);
        boolean approved = rows.stream().anyMatch(row -> row.getStatus() == ExtractionReviewStatus.APPROVED);
        document.setStatus(unresolved ? PatientDocumentStatus.REVIEW_REQUIRED
                : approved ? PatientDocumentStatus.APPROVED : PatientDocumentStatus.EXTRACTED);
        document.setProcessingMessage(null);
    }

    private PatientDocument ownedDocument(String email, Long id) { return ownedDocument(owner(email), id); }

    private PatientDocument ownedDocument(User patient, Long id) {
        return documents.findByIdAndPatientId(id, patient.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
    }

    private PatientDocumentExtraction ownedExtraction(Long documentId, Long extractionId, Long patientId) {
        return extractions.findOwnedForUpdate(extractionId, documentId, patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Document review item not found"));
    }

    private User owner(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private PatientDocumentResponse toResponse(PatientDocument document) {
        return PatientDocumentResponse.builder()
                .id(document.getId()).originalFilename(document.getOriginalFilename())
                .contentType(document.getContentType()).sizeBytes(document.getSizeBytes())
                .category(document.getCategory()).description(document.getDescription())
                .status(document.getStatus()).processingMessage(document.getProcessingMessage())
                .createdAt(document.getCreatedAt()).updatedAt(document.getUpdatedAt())
                .extractionCount(extractions.countByDocumentId(document.getId()))
                .aiProviderAvailable(aiProvider.isAvailable())
                .extractionMode("LOCAL_EXPLICIT_LABELS").build();
    }

    private PatientDocumentExtractionResponse toResponse(PatientDocumentExtraction extraction) {
        return PatientDocumentExtractionResponse.builder()
                .id(extraction.getId()).category(extraction.getCategory()).extractedValue(extraction.getExtractedValue())
                .dosage(extraction.getDosage()).frequency(extraction.getFrequency())
                .labValue(extraction.getLabValue()).unit(extraction.getUnit())
                .referenceRange(extraction.getReferenceRange()).sourcePage(extraction.getSourcePage())
                .sourceText(extraction.getSourceText()).confidenceLabel(extraction.getConfidenceLabel())
                .warning(extraction.getWarning()).status(extraction.getStatus())
                .patientRecordId(extraction.getPatientRecord() == null ? null : extraction.getPatientRecord().getId())
                .createdAt(extraction.getCreatedAt()).build();
    }

    private String safeProcessingMessage(ResponseStatusException ex) {
        String reason = ex.getReason();
        return reason == null ? "This document could not be processed." : reason;
    }

    private boolean registerStorageCleanup(String storageKey, boolean afterCommitOnly) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()
                || !TransactionSynchronizationManager.isActualTransactionActive()) {
            return false;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                boolean shouldDelete = afterCommitOnly
                        ? status == STATUS_COMMITTED
                        : status != STATUS_COMMITTED;
                if (shouldDelete) {
                    try {
                        storage.delete(storageKey);
                    } catch (IOException ex) {
                        logger.error("Could not clean up private document storage key {} after transaction completion.",
                                storageKey, ex);
                    }
                }
            }
        });
        return true;
    }

    private void deleteAfterFailedUpload(String storageKey, RuntimeException failure) {
        try {
            storage.delete(storageKey);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
            logger.error("Could not clean up private document storage key {} after upload persistence failed.",
                    storageKey, cleanupFailure);
        }
    }

    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private String sha256(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
