package com.ehp.backend.documents;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.documents.entity.ExtractionCategory;
import com.ehp.backend.documents.entity.ExtractionReviewStatus;
import com.ehp.backend.documents.entity.PatientDocumentCategory;
import com.ehp.backend.documents.entity.PatientDocumentStatus;
import com.ehp.backend.documents.repository.PatientDocumentRepository;
import com.ehp.backend.documents.service.DocumentFileValidator;
import com.ehp.backend.documents.service.ExtractedMedicalFact;
import com.ehp.backend.documents.service.ExtractedPageText;
import com.ehp.backend.documents.service.ExplicitLabelMedicalFactExtractor;
import com.ehp.backend.documents.service.MedicalDocumentTextExtractor;
import com.ehp.backend.documents.service.PatientDocumentService;
import com.ehp.backend.documents.service.PrivateDocumentStorage;
import com.ehp.backend.patient.repository.PatientHealthRecordRepository;
import com.ehp.backend.user.entity.Role;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/emergency_health_passport_migration_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
        "spring.datasource.username=${DB_USERNAME}",
        "spring.datasource.password=${DB_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=none",
        "documents.storage-root=${java.io.tmpdir}/ai-ehp-document-integration-tests"
})
@Transactional
class PatientDocumentsDatabaseIntegrationTest {
    private static final String STORAGE_KEY = "00000000-0000-0000-0000-000000000002.pdf";

    @Autowired UserRepository users;
    @Autowired PatientDocumentRepository documents;
    @Autowired PatientHealthRecordRepository healthRecords;
    @Autowired PatientDocumentService service;

    @MockitoBean PrivateDocumentStorage storage;
    @MockitoBean DocumentFileValidator validator;
    @MockitoBean MedicalDocumentTextExtractor textExtractor;
    @MockitoBean ExplicitLabelMedicalFactExtractor factExtractor;

    private User owner;
    private String ownerEmail;
    private String otherEmail;

    @BeforeEach
    void createSyntheticPatients() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        ownerEmail = "phase2-owner-" + suffix + "@example.invalid";
        otherEmail = "phase2-other-" + suffix + "@example.invalid";
        owner = patient(ownerEmail, "310" + suffix.substring(0, 7));
        patient(otherEmail, "320" + suffix.substring(7, 14));
    }

    @Test
    void uploadExtractionApprovalOwnershipAndDeletionPreserveApprovedRecord() throws Exception {
        byte[] content = "synthetic test document".getBytes();
        MockMultipartFile file = new MockMultipartFile("file", "synthetic.pdf", "application/pdf", content);
        when(validator.validate(any(), anyLong())).thenReturn(new DocumentFileValidator.ValidatedDocument(
                "synthetic.pdf", "application/pdf", ".pdf", content));
        when(storage.store(any(), anyString())).thenReturn(STORAGE_KEY);

        var uploaded = service.upload(ownerEmail, file, PatientDocumentCategory.LAB_REPORT, "Synthetic fixture");
        assertEquals(PatientDocumentStatus.UPLOADED, uploaded.getStatus());
        assertEquals(0, service.list(otherEmail).size());
        assertThrows(ResourceNotFoundException.class, () -> service.get(otherEmail, uploaded.getId()));

        when(storage.resolve(anyString())).thenReturn(Path.of("synthetic-private-file.pdf"));
        when(textExtractor.extract(any(), anyString())).thenReturn(List.of(
                new ExtractedPageText(1, "Allergy: Synthetic allergy")));
        when(factExtractor.extract(any())).thenReturn(List.of(new ExtractedMedicalFact(
                ExtractionCategory.ALLERGY, "Synthetic allergy", null, null,
                null, null, null, 1, "Allergy: Synthetic allergy")));

        var extracted = service.extract(ownerEmail, uploaded.getId());
        assertEquals(PatientDocumentStatus.REVIEW_REQUIRED, extracted.getStatus());
        assertEquals(0, healthRecords.findByUserIdOrderByCreatedAtDesc(owner.getId()).size());

        var item = service.listExtractions(ownerEmail, uploaded.getId()).get(0);
        assertEquals(ExtractionReviewStatus.PENDING, item.getStatus());
        var edited = new com.ehp.backend.documents.dto.UpdateDocumentExtractionRequest();
        edited.setExtractedValue("Synthetic allergy, reviewed");
        service.updateExtraction(ownerEmail, uploaded.getId(), item.getId(), edited);
        var approved = service.approve(ownerEmail, uploaded.getId(), List.of(item.getId())).get(0);

        assertEquals(ExtractionReviewStatus.APPROVED, approved.getStatus());
        var savedRecord = healthRecords.findByUserIdOrderByCreatedAtDesc(owner.getId()).get(0);
        assertEquals("Synthetic allergy, reviewed", savedRecord.getName());
        assertEquals("DOCUMENT_APPROVED", savedRecord.getSource());
        assertEquals(uploaded.getId(), savedRecord.getSourceDocumentId());
        assertThrows(ResourceNotFoundException.class,
                () -> service.listExtractions(otherEmail, uploaded.getId()));

        service.delete(ownerEmail, uploaded.getId());
        assertThrows(ResourceNotFoundException.class, () -> service.get(ownerEmail, uploaded.getId()));
        assertEquals(1, healthRecords.findByUserIdOrderByCreatedAtDesc(owner.getId()).size());
        assertNull(healthRecords.findByUserIdOrderByCreatedAtDesc(owner.getId()).get(0).getSourceDocumentId());
        verify(storage, never()).delete(STORAGE_KEY);
    }

    @AfterTransaction
    void uploadFileIsCleanedAfterTestTransactionRollsBack() throws Exception {
        verify(storage).delete(STORAGE_KEY);
    }

    private User patient(String email, String phone) {
        return users.saveAndFlush(User.builder().fullName("Synthetic Phase 2 Patient").email(email)
                .password("test-only-placeholder").phoneNumber(phone).role(Role.PATIENT).enabled(true).build());
    }
}
