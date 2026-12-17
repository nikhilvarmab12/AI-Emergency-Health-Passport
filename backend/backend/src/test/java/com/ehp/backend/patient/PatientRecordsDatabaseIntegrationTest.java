package com.ehp.backend.patient;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.emergency.dto.EmergencyPassportResponse;
import com.ehp.backend.emergency.service.EmergencyPassportService;
import com.ehp.backend.patient.dto.PatientEmergencyContactRequest;
import com.ehp.backend.patient.dto.PatientFamilyRecordRequest;
import com.ehp.backend.patient.dto.PatientHealthRecordRequest;
import com.ehp.backend.patient.dto.PatientProfileRequest;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.service.PatientEmergencyContactService;
import com.ehp.backend.patient.service.PatientFamilyRecordService;
import com.ehp.backend.patient.service.PatientHealthRecordService;
import com.ehp.backend.patient.service.PatientProfileService;
import com.ehp.backend.user.entity.Role;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/emergency_health_passport_migration_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
        "spring.datasource.username=${DB_USERNAME}",
        "spring.datasource.password=${DB_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=none",
        "documents.storage-root=${java.io.tmpdir}/ai-ehp-document-integration-tests"
})
@Transactional
class PatientRecordsDatabaseIntegrationTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private PatientHealthProfileRepository profiles;

    @Autowired
    private PatientProfileService profileService;

    @Autowired
    private PatientHealthRecordService healthRecordService;

    @Autowired
    private PatientFamilyRecordService familyRecordService;

    @Autowired
    private PatientEmergencyContactService emergencyContactService;

    @Autowired
    private EmergencyPassportService emergencyPassportService;

    private User owner;
    private User otherPatient;
    private String ownerEmail;
    private String otherPatientEmail;

    @BeforeEach
    void createSyntheticPatients() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        ownerEmail = "phase1-owner-" + suffix + "@example.invalid";
        otherPatientEmail = "phase1-other-" + suffix + "@example.invalid";
        owner = createPatient(ownerEmail, "111" + suffix.substring(0, 7));
        otherPatient = createPatient(otherPatientEmail, "222" + suffix.substring(7, 14));

        profiles.saveAndFlush(PatientHealthProfile.builder()
                .user(owner)
                .bloodGroup("O+")
                .allergies("Legacy profile allergy")
                .build());
    }

    @Test
    void profileCanBeReadAndUpdatedForAuthenticatedOwner() {
        assertEquals(ownerEmail, profileService.getProfile(ownerEmail).getEmail());

        var response = profileService.createOrUpdateProfile(ownerEmail,
                PatientProfileRequest.builder()
                        .fullName("Phase 1 Test Patient")
                        .phoneNumber(owner.getPhoneNumber())
                        .bloodGroup("A+")
                        .heightCm(175.0)
                        .weightKg(70.0)
                        .allergies("Updated profile allergy")
                        .build());

        assertEquals("Phase 1 Test Patient", response.getFullName());
        assertEquals("A+", response.getBloodGroup());
        assertEquals("Updated profile allergy", response.getAllergies());
        assertThrows(ResourceNotFoundException.class,
                () -> profileService.getProfile(otherPatientEmail));
    }

    @Test
    void medicalHistorySupportsCrudAndPreventsCrossPatientAccess() {
        var created = healthRecordService.create(ownerEmail,
                PatientHealthRecordRequest.builder()
                        .category("ALLERGY")
                        .name("Synthetic test allergy")
                        .severity("Moderate")
                        .description("Integration test fixture")
                        .build());
        assertEquals(1, healthRecordService.list(ownerEmail, "allergy").size());
        assertEquals(0, healthRecordService.list(otherPatientEmail, null).size());
        assertThrows(ResourceNotFoundException.class,
                () -> healthRecordService.update(otherPatientEmail, created.getId(),
                        PatientHealthRecordRequest.builder()
                                .category("ALLERGY").name("Unauthorized edit").build()));

        var updated = healthRecordService.update(ownerEmail, created.getId(),
                PatientHealthRecordRequest.builder()
                        .category("ALLERGY")
                        .name("Updated synthetic allergy")
                        .build());
        assertEquals("Updated synthetic allergy", updated.getName());

        healthRecordService.delete(ownerEmail, created.getId());
        assertTrue(healthRecordService.list(ownerEmail, null).isEmpty());
        assertThrows(ResourceNotFoundException.class,
                () -> healthRecordService.delete(otherPatientEmail, created.getId()));
    }

    @Test
    void familyRecordsSupportCrudAndPreventCrossPatientAccess() {
        var created = familyRecordService.create(ownerEmail,
                PatientFamilyRecordRequest.builder()
                        .memberName("Synthetic family member")
                        .relationship("Sibling")
                        .bloodGroup("B+")
                        .medicalConditions("Test fixture only")
                        .build());
        assertEquals(1, familyRecordService.list(ownerEmail).size());
        assertTrue(familyRecordService.list(otherPatientEmail).isEmpty());
        assertThrows(ResourceNotFoundException.class,
                () -> familyRecordService.update(otherPatientEmail, created.getId(),
                        PatientFamilyRecordRequest.builder()
                                .memberName("Unauthorized edit").relationship("Sibling").build()));

        var updated = familyRecordService.update(ownerEmail, created.getId(),
                PatientFamilyRecordRequest.builder()
                        .memberName("Updated synthetic family member")
                        .relationship("Sibling")
                        .build());
        assertEquals("Updated synthetic family member", updated.getMemberName());

        familyRecordService.delete(ownerEmail, created.getId());
        assertTrue(familyRecordService.list(ownerEmail).isEmpty());
        assertThrows(ResourceNotFoundException.class,
                () -> familyRecordService.delete(otherPatientEmail, created.getId()));
    }

    @Test
    void emergencyContactsSupportCrudOwnershipAndPassportPrimarySync() {
        var first = emergencyContactService.create(ownerEmail,
                PatientEmergencyContactRequest.builder()
                        .contactName("Synthetic contact one")
                        .relationship("Sibling")
                        .phoneNumber("+1 (555) 010-0101")
                        .build());
        assertTrue(first.isPrimaryContact(), "The first saved contact becomes primary.");
        EmergencyPassportResponse passport = emergencyPassportService.getEmergencyPassport(ownerEmail);
        assertEquals(first.getContactName(), passport.getEmergencyContactName());
        assertEquals(first.getPhoneNumber(), passport.getEmergencyContactPhone());

        var second = emergencyContactService.create(ownerEmail,
                PatientEmergencyContactRequest.builder()
                        .contactName("Synthetic contact two")
                        .relationship("Friend")
                        .phoneNumber("+1 (555) 010-0202")
                        .primaryContact(true)
                        .build());
        assertTrue(second.isPrimaryContact());
        assertFalse(emergencyContactService.list(ownerEmail).stream()
                .filter(contact -> contact.getId().equals(first.getId()))
                .findFirst().orElseThrow().isPrimaryContact());
        passport = emergencyPassportService.getEmergencyPassport(ownerEmail);
        assertEquals(second.getContactName(), passport.getEmergencyContactName());

        assertThrows(ResourceNotFoundException.class,
                () -> emergencyContactService.update(otherPatientEmail, second.getId(),
                        PatientEmergencyContactRequest.builder()
                                .contactName("Unauthorized edit")
                                .relationship("Friend")
                                .phoneNumber("+1 (555) 010-0202")
                                .build()));

        emergencyContactService.delete(ownerEmail, second.getId());
        passport = emergencyPassportService.getEmergencyPassport(ownerEmail);
        assertEquals(first.getContactName(), passport.getEmergencyContactName());
        assertTrue(emergencyContactService.list(ownerEmail).stream()
                .filter(contact -> contact.getId().equals(first.getId()))
                .findFirst().orElseThrow().isPrimaryContact());

        emergencyContactService.delete(ownerEmail, first.getId());
        assertNull(emergencyPassportService.getEmergencyPassport(ownerEmail).getEmergencyContactName());
        assertThrows(ResourceNotFoundException.class,
                () -> emergencyContactService.delete(otherPatientEmail, first.getId()));
    }

    private User createPatient(String email, String phoneNumber) {
        return users.saveAndFlush(User.builder()
                .fullName("Synthetic Phase 1 Test Patient")
                .email(email)
                .password("test-only-placeholder")
                .phoneNumber(phoneNumber)
                .role(Role.PATIENT)
                .enabled(true)
                .build());
    }
}
