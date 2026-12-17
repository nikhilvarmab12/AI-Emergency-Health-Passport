package com.ehp.backend.documents.service.impl;

import com.ehp.backend.documents.entity.*;
import com.ehp.backend.documents.repository.PatientDocumentExtractionRepository;
import com.ehp.backend.documents.repository.PatientDocumentRepository;
import com.ehp.backend.documents.service.DocumentFileValidator;
import com.ehp.backend.documents.service.ExplicitLabelMedicalFactExtractor;
import com.ehp.backend.documents.service.MedicalDocumentAiProvider;
import com.ehp.backend.documents.service.MedicalDocumentTextExtractor;
import com.ehp.backend.documents.service.PrivateDocumentStorage;
import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.entity.PatientHealthRecord;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.Role;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientDocumentServiceImplTest {
    private static final String EMAIL = "owner@example.invalid";

    @Mock PatientDocumentRepository documents;
    @Mock PatientDocumentExtractionRepository extractions;
    @Mock UserRepository users;
    @Mock PatientHealthRecordRepository healthRecords;
    @Mock PatientHealthProfileRepository profiles;
    @Mock DocumentFileValidator validator;
    @Mock PrivateDocumentStorage storage;
    @Mock MedicalDocumentTextExtractor textExtractor;
    @Mock ExplicitLabelMedicalFactExtractor factExtractor;
    @Mock MedicalDocumentAiProvider aiProvider;
    @InjectMocks PatientDocumentServiceImpl service;

    private User patient;
    private PatientDocument document;
    private PatientDocumentExtraction pending;

    @BeforeEach
    void setUp() {
        patient = User.builder().id(42L).email(EMAIL).fullName("Synthetic Patient")
                .phoneNumber("1234567890").password("unused").role(Role.PATIENT).enabled(true).build();
        document = PatientDocument.builder().id(5L).patient(patient).storageKey("00000000-0000-0000-0000-000000000005.pdf")
                .contentType("application/pdf").originalFilename("synthetic.pdf").sizeBytes(20)
                .category(PatientDocumentCategory.LAB_REPORT).status(PatientDocumentStatus.UPLOADED).build();
        pending = PatientDocumentExtraction.builder().id(8L).document(document)
                .category(ExtractionCategory.ALLERGY).extractedValue("Penicillin")
                .sourceText("Allergy: Penicillin").confidenceLabel("EXPLICIT_LABEL_MATCH")
                .status(ExtractionReviewStatus.PENDING).build();
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(patient));
    }

    @Test
    void extractionCreatesReviewSuggestionsButDoesNotWritePatientHealthRecords() throws Exception {
        when(extractions.countByDocumentId(document.getId())).thenReturn(1L);
        when(aiProvider.isAvailable()).thenReturn(false);
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(documents.saveAndFlush(document)).thenReturn(document);
        when(storage.resolve(document.getStorageKey())).thenReturn(Path.of("private", "synthetic.pdf"));
        when(textExtractor.extract(any(), eq("application/pdf")))
                .thenReturn(List.of(new com.ehp.backend.documents.service.ExtractedPageText(1, "Allergy: Penicillin")));
        when(factExtractor.extract(any())).thenReturn(List.of(
                new com.ehp.backend.documents.service.ExtractedMedicalFact(ExtractionCategory.ALLERGY,
                        "Penicillin", null, null, null, null, null, 1, "Allergy: Penicillin")));

        var response = service.extract(EMAIL, document.getId());

        assertEquals(PatientDocumentStatus.REVIEW_REQUIRED, response.getStatus());
        assertFalse(response.isAiProviderAvailable());
        assertEquals("LOCAL_EXPLICIT_LABELS", response.getExtractionMode());
        verify(extractions).saveAll(any());
        verify(healthRecords, never()).save(any());
        verify(profiles, never()).save(any());
    }

    @Test
    void explicitNegativeAllergyExtractionIsMarkedReviewOnly() throws Exception {
        when(extractions.countByDocumentId(document.getId())).thenReturn(0L);
        when(aiProvider.isAvailable()).thenReturn(false);
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(documents.saveAndFlush(document)).thenReturn(document);
        when(storage.resolve(document.getStorageKey())).thenReturn(Path.of("private", "synthetic.pdf"));
        when(textExtractor.extract(any(), eq("application/pdf")))
                .thenReturn(List.of(new com.ehp.backend.documents.service.ExtractedPageText(
                        1, "Allergies: No known allergies.")));
        when(factExtractor.extract(any())).thenReturn(List.of(
                new com.ehp.backend.documents.service.ExtractedMedicalFact(
                        ExtractionCategory.ALLERGY, "Penicillin", null, null, null,
                        null, null, 1, "Allergies: No known allergies.")));

        service.extract(EMAIL, document.getId());

        verify(extractions).saveAll(argThat(rows -> {
            PatientDocumentExtraction row = rows.iterator().next();
            return "ALLERGY_NEGATIVE_REQUIRES_REVIEW".equals(row.getConfidenceLabel())
                    && row.getWarning().contains("not a positive allergy")
                    && row.getStatus() == ExtractionReviewStatus.PENDING;
        }));
        verify(healthRecords, never()).save(any());
    }

    @Test
    void substanceSpecificNegativeAllergyExtractionIsContextOnly() throws Exception {
        when(extractions.countByDocumentId(document.getId())).thenReturn(0L);
        when(aiProvider.isAvailable()).thenReturn(false);
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(documents.saveAndFlush(document)).thenReturn(document);
        when(storage.resolve(document.getStorageKey())).thenReturn(Path.of("private", "synthetic.pdf"));
        when(textExtractor.extract(any(), eq("application/pdf")))
                .thenReturn(List.of(new com.ehp.backend.documents.service.ExtractedPageText(
                        1, "Allergy: No known allergy to penicillin.")));
        when(factExtractor.extract(any())).thenReturn(List.of(
                new com.ehp.backend.documents.service.ExtractedMedicalFact(
                        ExtractionCategory.ALLERGY, "Penicillin", null, null, null,
                        null, null, 1, "Allergy: No known allergy to penicillin.")));

        service.extract(EMAIL, document.getId());

        verify(extractions).saveAll(argThat(rows -> {
            PatientDocumentExtraction row = rows.iterator().next();
            return "ALLERGY_SUBSTANCE_SPECIFIC_NEGATIVE_REQUIRES_REVIEW"
                    .equals(row.getConfidenceLabel())
                    && row.getWarning().contains("does not establish overall allergy status")
                    && row.getStatus() == ExtractionReviewStatus.PENDING;
        }));
        verify(healthRecords, never()).save(any());
    }

    @Test
    void extractionMarksNewNegativeAndUncertainPhrasesReviewOnly() throws Exception {
        when(extractions.countByDocumentId(document.getId())).thenReturn(0L);
        when(aiProvider.isAvailable()).thenReturn(false);
        when(documents.findByIdAndPatientId(document.getId(), patient.getId()))
                .thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(documents.saveAndFlush(document)).thenReturn(document);
        when(storage.resolve(document.getStorageKey())).thenReturn(Path.of("private", "synthetic.pdf"));
        when(textExtractor.extract(any(), eq("application/pdf")))
                .thenReturn(List.of(new com.ehp.backend.documents.service.ExtractedPageText(
                        1, "Allergies: NKDA; not allergic to aspirin; likely allergy to penicillin")));
        when(factExtractor.extract(any())).thenReturn(List.of(
                new com.ehp.backend.documents.service.ExtractedMedicalFact(
                        ExtractionCategory.ALLERGY, "NKDA", null, null, null,
                        null, null, 1, "Allergies: NKDA"),
                new com.ehp.backend.documents.service.ExtractedMedicalFact(
                        ExtractionCategory.ALLERGY, "Aspirin", null, null, null,
                        null, null, 1, "Not allergic to aspirin"),
                new com.ehp.backend.documents.service.ExtractedMedicalFact(
                        ExtractionCategory.ALLERGY, "Penicillin", null, null, null,
                        null, null, 1, "Likely allergy to penicillin")));

        service.extract(EMAIL, document.getId());

        verify(extractions).saveAll(argThat(rows -> {
            List<PatientDocumentExtraction> saved = new ArrayList<>();
            rows.forEach(saved::add);
            return saved.size() == 3
                    && "ALLERGY_NEGATIVE_REQUIRES_REVIEW"
                            .equals(saved.get(0).getConfidenceLabel())
                    && "ALLERGY_SUBSTANCE_SPECIFIC_NEGATIVE_REQUIRES_REVIEW"
                            .equals(saved.get(1).getConfidenceLabel())
                    && "ALLERGY_UNCERTAIN_REQUIRES_REVIEW"
                            .equals(saved.get(2).getConfidenceLabel())
                    && saved.stream().allMatch(
                            row -> row.getStatus() == ExtractionReviewStatus.PENDING);
        }));
        verify(healthRecords, never()).save(any());
    }

    @Test
    void negativeAllergyCannotBeApprovedAsPositiveEvenWithStaleConfidenceLabel() {
        document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);
        PatientDocumentExtraction negative = PatientDocumentExtraction.builder()
                .id(11L)
                .document(document)
                .category(ExtractionCategory.ALLERGY)
                .extractedValue("No known allergies.")
                .sourceText("Allergies: No known allergies.")
                .confidenceLabel("EXPLICIT_LABEL_MATCH")
                .status(ExtractionReviewStatus.PENDING)
                .build();
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(extractions.findOwnedForUpdate(negative.getId(), document.getId(), patient.getId()))
                .thenReturn(Optional.of(negative));
        when(extractions.findOwnedByDocument(document.getId(), patient.getId()))
                .thenReturn(List.of(negative));
        when(extractions.save(any(PatientDocumentExtraction.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.approve(EMAIL, document.getId(), List.of(negative.getId()));

        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(0).getStatus());
        assertEquals("ALLERGY_NEGATIVE_REQUIRES_REVIEW", result.get(0).getConfidenceLabel());
        assertTrue(result.get(0).getWarning().contains("cannot be saved as one"));
        verify(healthRecords, never()).save(any());
    }

    @Test
    void substanceSpecificNegativeCannotBeApprovedAsPositiveWithStaleConfidenceLabel() {
        document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);
        PatientDocumentExtraction negative = PatientDocumentExtraction.builder()
                .id(12L)
                .document(document)
                .category(ExtractionCategory.ALLERGY)
                .extractedValue("Penicillin")
                .sourceText("Allergy: No known allergy to penicillin.")
                .confidenceLabel("EXPLICIT_LABEL_MATCH")
                .status(ExtractionReviewStatus.PENDING)
                .build();
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(extractions.findOwnedForUpdate(negative.getId(), document.getId(), patient.getId()))
                .thenReturn(Optional.of(negative));
        when(extractions.findOwnedByDocument(document.getId(), patient.getId()))
                .thenReturn(List.of(negative));
        when(extractions.save(any(PatientDocumentExtraction.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.approve(EMAIL, document.getId(), List.of(negative.getId()));

        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(0).getStatus());
        assertEquals(
                "ALLERGY_SUBSTANCE_SPECIFIC_NEGATIVE_REQUIRES_REVIEW",
                result.get(0).getConfidenceLabel());
        assertTrue(result.get(0).getWarning().contains("cannot be saved as a positive allergy"));
        verify(healthRecords, never()).save(any());
    }

    @Test
    void globalNegativeAndUncertainAllergiesCannotBeApprovedWithStalePositiveLabels() {
        document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);
        PatientDocumentExtraction nkda = allergyExtraction(
                31L, "NKDA", "Allergies: NKDA");
        PatientDocumentExtraction denial = allergyExtraction(
                32L, "Aspirin", "Not allergic to aspirin");
        PatientDocumentExtraction uncertain = allergyExtraction(
                33L, "Penicillin", "Likely allergy to penicillin");
        PatientDocumentExtraction ambiguous = allergyExtraction(
                34L, "Aspirin", "No known allergy to penicillin, but hives after aspirin");
        List<PatientDocumentExtraction> selections = List.of(nkda, denial, uncertain, ambiguous);

        when(documents.findByIdAndPatientId(document.getId(), patient.getId()))
                .thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        for (PatientDocumentExtraction extraction : selections) {
            when(extractions.findOwnedForUpdate(
                    extraction.getId(), document.getId(), patient.getId()))
                    .thenReturn(Optional.of(extraction));
            when(extractions.save(extraction)).thenAnswer(call -> call.getArgument(0));
        }
        when(extractions.findOwnedByDocument(document.getId(), patient.getId()))
                .thenReturn(selections);

        var result = service.approve(
                EMAIL, document.getId(), selections.stream().map(PatientDocumentExtraction::getId).toList());

        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(0).getStatus());
        assertEquals("ALLERGY_NEGATIVE_REQUIRES_REVIEW", result.get(0).getConfidenceLabel());
        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(1).getStatus());
        assertEquals(
                "ALLERGY_SUBSTANCE_SPECIFIC_NEGATIVE_REQUIRES_REVIEW",
                result.get(1).getConfidenceLabel());
        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(2).getStatus());
        assertEquals("ALLERGY_UNCERTAIN_REQUIRES_REVIEW", result.get(2).getConfidenceLabel());
        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(3).getStatus());
        assertEquals("ALLERGY_UNCERTAIN_REQUIRES_REVIEW", result.get(3).getConfidenceLabel());
        verify(healthRecords, never()).save(any());
    }

    @Test
    void reviewOnlyAllergySuggestionsCannotBeEditedIntoPositiveRecords() {
        PatientDocumentExtraction negative = allergyExtraction(
                41L, "NKDA", "Allergies: NKDA");
        PatientDocumentExtraction uncertain = allergyExtraction(
                42L, "Penicillin", "Likely allergy to penicillin");
        when(documents.findByIdAndPatientId(document.getId(), patient.getId()))
                .thenReturn(Optional.of(document));
        when(extractions.findOwnedForUpdate(negative.getId(), document.getId(), patient.getId()))
                .thenReturn(Optional.of(negative));
        when(extractions.findOwnedForUpdate(uncertain.getId(), document.getId(), patient.getId()))
                .thenReturn(Optional.of(uncertain));
        var request = new com.ehp.backend.documents.dto.UpdateDocumentExtractionRequest();
        request.setExtractedValue("Aspirin");

        assertThrows(ResponseStatusException.class,
                () -> service.updateExtraction(EMAIL, document.getId(), negative.getId(), request));
        assertThrows(ResponseStatusException.class,
                () -> service.updateExtraction(EMAIL, document.getId(), uncertain.getId(), request));
        verify(extractions, never()).save(any(PatientDocumentExtraction.class));
    }

    @Test
    void approvingAnExplicitlySelectedItemCreatesLinkedApprovedHealthRecord() {
        document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(extractions.save(any(PatientDocumentExtraction.class))).thenAnswer(call -> call.getArgument(0));
        when(extractions.findOwnedForUpdate(pending.getId(), document.getId(), patient.getId()))
                .thenReturn(Optional.of(pending));
        when(extractions.findOwnedByDocument(document.getId(), patient.getId())).thenReturn(List.of(pending));
        when(healthRecords.existsByUserIdAndCategoryIgnoreCaseAndNameIgnoreCase(
                patient.getId(), "ALLERGY", "Penicillin")).thenReturn(false);

        var result = service.approve(EMAIL, document.getId(), List.of(pending.getId()));

        ArgumentCaptor<com.ehp.backend.patient.entity.PatientHealthRecord> recordCaptor =
                ArgumentCaptor.forClass(com.ehp.backend.patient.entity.PatientHealthRecord.class);
        verify(healthRecords).save(recordCaptor.capture());
        var saved = recordCaptor.getValue();
        assertEquals("ALLERGY", saved.getCategory());
        assertEquals("Penicillin", saved.getName());
        assertEquals("DOCUMENT_APPROVED", saved.getSource());
        assertEquals(document.getId(), saved.getSourceDocumentId());
        assertEquals(ExtractionReviewStatus.APPROVED, result.get(0).getStatus());
    }

    private PatientDocumentExtraction allergyExtraction(Long id, String value, String sourceText) {
        return PatientDocumentExtraction.builder()
                .id(id)
                .document(document)
                .category(ExtractionCategory.ALLERGY)
                .extractedValue(value)
                .sourceText(sourceText)
                .confidenceLabel("EXPLICIT_LABEL_MATCH")
                .status(ExtractionReviewStatus.PENDING)
                .build();
    }

    @Test
    void duplicateApprovalIsFlaggedAndDoesNotOverwriteOrInsert() {
        document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(extractions.save(any(PatientDocumentExtraction.class))).thenAnswer(call -> call.getArgument(0));
        when(extractions.findOwnedForUpdate(pending.getId(), document.getId(), patient.getId()))
                .thenReturn(Optional.of(pending));
        when(extractions.findOwnedByDocument(document.getId(), patient.getId())).thenReturn(List.of(pending));
        when(healthRecords.existsByUserIdAndCategoryIgnoreCaseAndNameIgnoreCase(
                patient.getId(), "ALLERGY", "Penicillin")).thenReturn(true);

        var result = service.approve(EMAIL, document.getId(), List.of(pending.getId()));

        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(0).getStatus());
        verify(healthRecords, never()).save(any());
    }

    @Test
    void conflictingBloodGroupApprovalDoesNotOverwriteExistingProfile() {
        document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);
        PatientDocumentExtraction bloodGroup = PatientDocumentExtraction.builder().id(10L).document(document)
                .category(ExtractionCategory.BLOOD_GROUP).extractedValue("A+")
                .confidenceLabel("EXPLICIT_LABEL_MATCH").status(ExtractionReviewStatus.PENDING).build();
        PatientHealthProfile profile = PatientHealthProfile.builder().id(7L).user(patient).bloodGroup("O+").build();
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.save(any(PatientDocument.class))).thenAnswer(call -> call.getArgument(0));
        when(extractions.findOwnedForUpdate(bloodGroup.getId(), document.getId(), patient.getId()))
                .thenReturn(Optional.of(bloodGroup));
        when(extractions.findOwnedByDocument(document.getId(), patient.getId())).thenReturn(List.of(bloodGroup));
        when(extractions.save(any(PatientDocumentExtraction.class))).thenAnswer(call -> call.getArgument(0));
        when(profiles.findByUserId(patient.getId())).thenReturn(Optional.of(profile));

        var result = service.approve(EMAIL, document.getId(), List.of(bloodGroup.getId()));

        assertEquals("O+", profile.getBloodGroup());
        assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(0).getStatus());
        verify(profiles, never()).save(any());
    }

@Test
void positiveSurgerySuggestionCanStillBeApproved() {
    document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);

    PatientDocumentExtraction surgery = PatientDocumentExtraction.builder()
            .id(21L)
            .document(document)
            .category(ExtractionCategory.SURGERY)
            .extractedValue("Appendectomy")
            .sourceText("Past Surgery: Appendectomy")
            .confidenceLabel("EXPLICIT_LABEL_MATCH")
            .status(ExtractionReviewStatus.PENDING)
            .build();

    when(documents.findByIdAndPatientId(document.getId(), patient.getId()))
            .thenReturn(Optional.of(document));
    when(documents.save(any(PatientDocument.class)))
            .thenAnswer(call -> call.getArgument(0));
    when(extractions.findOwnedForUpdate(
            surgery.getId(), document.getId(), patient.getId()))
            .thenReturn(Optional.of(surgery));
    when(extractions.findOwnedByDocument(document.getId(), patient.getId()))
            .thenReturn(List.of(surgery));
    when(extractions.save(any(PatientDocumentExtraction.class)))
            .thenAnswer(call -> call.getArgument(0));
    when(healthRecords.existsByUserIdAndCategoryIgnoreCaseAndNameIgnoreCase(
            patient.getId(), "SURGERY", "Appendectomy"))
            .thenReturn(false);

    var result = service.approve(
            EMAIL, document.getId(), List.of(surgery.getId()));

    assertEquals(ExtractionReviewStatus.APPROVED, result.get(0).getStatus());

    ArgumentCaptor<com.ehp.backend.patient.entity.PatientHealthRecord> captor =
            ArgumentCaptor.forClass(
                    com.ehp.backend.patient.entity.PatientHealthRecord.class);

    verify(healthRecords).save(captor.capture());

    assertEquals("SURGERY", captor.getValue().getCategory());
    assertEquals("Appendectomy", captor.getValue().getName());
    assertEquals("DOCUMENT_APPROVED", captor.getValue().getSource());
    assertEquals(document.getId(), captor.getValue().getSourceDocumentId());
}


@Test
void explicitNegativeSurgeryObservationCannotBeApprovedAsSurgeryRecord() {
    document.setStatus(PatientDocumentStatus.REVIEW_REQUIRED);

    PatientDocumentExtraction negativeSurgery = PatientDocumentExtraction.builder()
            .id(20L)
            .document(document)
            .category(ExtractionCategory.OBSERVATION)
            .extractedValue("No previous surgery")
            .sourceText("Past Surgery: No previous surgery")
            .confidenceLabel("EXPLICIT_NEGATIVE_REQUIRES_REVIEW")
            .status(ExtractionReviewStatus.PENDING)
            .build();

    when(documents.findByIdAndPatientId(document.getId(), patient.getId()))
            .thenReturn(Optional.of(document));
    when(documents.save(any(PatientDocument.class)))
            .thenAnswer(call -> call.getArgument(0));
    when(extractions.findOwnedForUpdate(
            negativeSurgery.getId(), document.getId(), patient.getId()))
            .thenReturn(Optional.of(negativeSurgery));
    when(extractions.findOwnedByDocument(document.getId(), patient.getId()))
            .thenReturn(List.of(negativeSurgery));
    when(extractions.save(any(PatientDocumentExtraction.class)))
            .thenAnswer(call -> call.getArgument(0));

    var result = service.approve(
            EMAIL, document.getId(), List.of(negativeSurgery.getId()));

    assertEquals(ExtractionReviewStatus.NEEDS_REVIEW, result.get(0).getStatus());
    assertEquals(
            "EXPLICIT_NEGATIVE_REQUIRES_REVIEW",
            result.get(0).getConfidenceLabel());

    verify(healthRecords, never()).save(any());
    verify(profiles, never()).save(any());
}

    @Test
    void documentOwnershipIsRequiredForDetailAccess() {
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.get(EMAIL, document.getId()));
    }

    @Test
    void allDocumentOperationsHideDocumentsOwnedByAnotherPatient() throws Exception {
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.empty());
        var edit = new com.ehp.backend.documents.dto.UpdateDocumentExtractionRequest();
        edit.setExtractedValue("Reviewed value");

        assertThrows(ResourceNotFoundException.class, () -> service.getFile(EMAIL, document.getId()));
        assertThrows(ResourceNotFoundException.class, () -> service.extract(EMAIL, document.getId()));
        assertThrows(ResourceNotFoundException.class, () -> service.listExtractions(EMAIL, document.getId()));
        assertThrows(ResourceNotFoundException.class,
                () -> service.updateExtraction(EMAIL, document.getId(), 8L, edit));
        assertThrows(ResourceNotFoundException.class,
                () -> service.approve(EMAIL, document.getId(), List.of(8L)));
        assertThrows(ResourceNotFoundException.class,
                () -> service.reject(EMAIL, document.getId(), List.of(8L)));
        assertThrows(ResourceNotFoundException.class, () -> service.delete(EMAIL, document.getId()));

        verify(storage, never()).resolve(anyString());
        verify(storage, never()).delete(anyString());
        verify(extractions, never()).findOwnedForUpdate(anyLong(), anyLong(), anyLong());
        verify(extractions, never()).findOwnedByDocument(anyLong(), anyLong());
    }

    @Test
    void uploadFileIsRemovedWhenDatabaseTransactionRollsBack() throws Exception {
        byte[] content = new byte[]{1, 2, 3};
        String storageKey = "00000000-0000-0000-0000-000000000005.pdf";
        when(documents.countByPatientId(patient.getId())).thenReturn(0L);
        when(validator.validate(any(), anyLong())).thenReturn(
                new DocumentFileValidator.ValidatedDocument("synthetic.pdf", "application/pdf", ".pdf", content));
        when(storage.store(content, ".pdf")).thenReturn(storageKey);
        when(documents.save(any(PatientDocument.class)))
                .thenThrow(new DataAccessResourceFailureException("synthetic database failure"));

        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertThrows(DataAccessResourceFailureException.class,
                    () -> service.upload(EMAIL, new MockMultipartFile(
                            "file", "synthetic.pdf", "application/pdf", content),
                            PatientDocumentCategory.LAB_REPORT, null));
            verify(storage, never()).delete(storageKey);

            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            verify(storage).delete(storageKey);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void documentFileIsRemovedOnlyAfterDeleteTransactionCommits() throws Exception {
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(healthRecords.findBySourceDocumentId(document.getId())).thenReturn(List.of());
        when(profiles.findByBloodGroupSourceDocumentId(document.getId())).thenReturn(Optional.empty());
        when(extractions.findOwnedByDocument(document.getId(), patient.getId())).thenReturn(List.of());

        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            service.delete(EMAIL, document.getId());
            verify(storage, never()).delete(document.getStorageKey());

            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            }
            verify(storage).delete(document.getStorageKey());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    @Test
    void deletingSourceDocumentClearsReferencesButKeepsRecordProvenance() throws Exception {
        PatientHealthRecord editedRecord = PatientHealthRecord.builder()
                .id(71L)
                .user(patient)
                .category("ALLERGY")
                .name("Amoxicillin")
                .source("DOCUMENT_APPROVED_EDITED")
                .sourceDocumentId(document.getId())
                .build();
        PatientHealthRecord unchangedRecord = PatientHealthRecord.builder()
                .id(72L)
                .user(patient)
                .category("MEDICATION")
                .name("Synthetic medication")
                .source("DOCUMENT_APPROVED")
                .sourceDocumentId(document.getId())
                .build();
        when(documents.findByIdAndPatientId(document.getId(), patient.getId()))
                .thenReturn(Optional.of(document));
        when(healthRecords.findBySourceDocumentId(document.getId()))
                .thenReturn(List.of(editedRecord, unchangedRecord));
        when(profiles.findByBloodGroupSourceDocumentId(document.getId()))
                .thenReturn(Optional.empty());
        when(extractions.findOwnedByDocument(document.getId(), patient.getId()))
                .thenReturn(List.of());

        service.delete(EMAIL, document.getId());

        assertEquals("DOCUMENT_APPROVED_EDITED", editedRecord.getSource());
        assertEquals("DOCUMENT_APPROVED", unchangedRecord.getSource());
        assertNull(editedRecord.getSourceDocumentId());
        assertNull(unchangedRecord.getSourceDocumentId());
        assertTrue(com.ehp.backend.patient.service.PatientHealthRecordFormatter
                .append(null, List.of(editedRecord), "ALLERGY")
                .contains("Document-derived information, edited by patient; original source unavailable"));
        verify(documents).delete(document);
    }

    @Test
    void deletingDocumentRejectsProvenanceLinkedToAnotherPatient() throws Exception {
        User otherPatient = User.builder().id(43L).email("other@example.invalid").build();
        PatientHealthProfile otherProfile = PatientHealthProfile.builder().id(9L).user(otherPatient)
                .bloodGroupSourceDocumentId(document.getId()).build();
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(healthRecords.findBySourceDocumentId(document.getId())).thenReturn(List.of());
        when(profiles.findByBloodGroupSourceDocumentId(document.getId())).thenReturn(Optional.of(otherProfile));

        assertThrows(ResponseStatusException.class, () -> service.delete(EMAIL, document.getId()));

        verify(documents, never()).delete(any(PatientDocument.class));
        verify(storage, never()).delete(anyString());
    }

    @Test
    void extractionPersistenceFailureIsNotConvertedToDocumentFailure() throws Exception {
        document.setStatus(PatientDocumentStatus.UPLOADED);
        when(documents.findByIdAndPatientId(document.getId(), patient.getId())).thenReturn(Optional.of(document));
        when(documents.saveAndFlush(document)).thenReturn(document);
        when(storage.resolve(document.getStorageKey())).thenReturn(Path.of("private", "synthetic.pdf"));
        when(textExtractor.extract(any(), eq("application/pdf")))
                .thenReturn(List.of(new com.ehp.backend.documents.service.ExtractedPageText(1, "Allergy: Penicillin")));
        when(aiProvider.extract(any())).thenReturn(Optional.empty());
        when(factExtractor.extract(any())).thenReturn(List.of(
                new com.ehp.backend.documents.service.ExtractedMedicalFact(ExtractionCategory.ALLERGY,
                        "Penicillin", null, null, null, null, null, 1, "Allergy: Penicillin")));
        when(healthRecords.existsByUserIdAndCategoryIgnoreCaseAndNameIgnoreCase(
                patient.getId(), "ALLERGY", "Penicillin")).thenReturn(false);
        org.mockito.Mockito.doThrow(new DataAccessResourceFailureException("synthetic database failure"))
                .when(extractions).saveAll(any());

        assertThrows(DataAccessResourceFailureException.class, () -> service.extract(EMAIL, document.getId()));
        assertEquals(PatientDocumentStatus.PROCESSING, document.getStatus());
    }
}
