package com.ehp.backend.patient.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatientDtoValidationTest {
    private static jakarta.validation.ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() { factory.close(); }

    @Test
    void rejectsInvalidProfilePhoneAndMeasurementRanges() {
        PatientProfileRequest request = PatientProfileRequest.builder()
                .phoneNumber("bad phone number!").heightCm(900.0).weightKg(-4.0).build();
        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void permitsOptionalProfileValuesToRemainEmpty() {
        PatientProfileRequest request = PatientProfileRequest.builder()
                .phoneNumber("").bloodGroup("").build();
        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsUnsupportedHistoryCategoryAndMissingName() {
        PatientHealthRecordRequest request = PatientHealthRecordRequest.builder()
                .category("DIAGNOSIS").name(" ").build();
        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void acceptsValidFamilyAndEmergencyContactFields() {
        PatientFamilyRecordRequest family = PatientFamilyRecordRequest.builder()
                .memberName("Family member").relationship("Sibling").bloodGroup("O+").build();
        PatientEmergencyContactRequest contact = PatientEmergencyContactRequest.builder()
                .contactName("Trusted contact").relationship("Friend")
                .phoneNumber("+1 (555) 010-1234").email("contact@example.test").build();
        assertTrue(validator.validate(family).isEmpty());
        assertTrue(validator.validate(contact).isEmpty());
    }

    @Test
    void rejectsMalformedEmergencyContactPhoneAndEmail() {
        PatientEmergencyContactRequest contact = PatientEmergencyContactRequest.builder()
                .contactName("Trusted contact").relationship("Friend")
                .phoneNumber("phone").email("invalid-email").build();
        assertFalse(validator.validate(contact).isEmpty());
    }
}
