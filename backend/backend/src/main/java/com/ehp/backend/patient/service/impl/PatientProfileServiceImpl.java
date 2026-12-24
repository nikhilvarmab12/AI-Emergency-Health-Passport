package com.ehp.backend.patient.service.impl;

import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.common.exception.PhoneNumberAlreadyExistsException;
import com.ehp.backend.patient.dto.PatientProfileRequest;
import com.ehp.backend.patient.dto.PatientProfileResponse;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.entity.PatientEmergencyContact;
import com.ehp.backend.patient.repository.PatientEmergencyContactRepository;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.service.PatientProfileService;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PatientProfileServiceImpl
        implements PatientProfileService {

    private final PatientHealthProfileRepository profileRepository;
    private final PatientEmergencyContactRepository emergencyContactRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public PatientProfileResponse createOrUpdateProfile(
            String email,
            PatientProfileRequest request) {

        User user = userRepository.findByEmailForUpdate(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        PatientHealthProfile profile =
                profileRepository.findByUserId(user.getId())
                        .orElse(
                                PatientHealthProfile.builder()
                                        .user(user)
                                        .build()
                        );

        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName().trim());
        }
        if (request.getPhoneNumber() != null && !request.getPhoneNumber().isBlank()) {
            String phoneNumber = request.getPhoneNumber().trim();
            userRepository.findByPhoneNumber(phoneNumber)
                    .filter(existing -> !existing.getId().equals(user.getId()))
                    .ifPresent(existing -> {
                        throw new PhoneNumberAlreadyExistsException("Phone number is already registered");
                    });
            user.setPhoneNumber(phoneNumber);
        }
        userRepository.save(user);

        profile.setDateOfBirth(request.getDateOfBirth());
        profile.setGender(request.getGender());
        if (!Objects.equals(normalize(profile.getBloodGroup()), normalize(request.getBloodGroup()))) {
            profile.setBloodGroupSourceDocumentId(null);
        }
        profile.setBloodGroup(request.getBloodGroup());
        profile.setHeightCm(request.getHeightCm());
        profile.setWeightKg(request.getWeightKg());
        profile.setAllergies(request.getAllergies());
        profile.setChronicDiseases(request.getChronicDiseases());
        profile.setCurrentMedications(
                request.getCurrentMedications()
        );
        profile.setPreviousSurgeries(
                request.getPreviousSurgeries()
        );
        synchronizeEmergencyContact(user, profile, request);
        profile.setMedicalNotes(request.getMedicalNotes());

        PatientHealthProfile saved =
                profileRepository.save(profile);

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PatientProfileResponse getProfile(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        PatientHealthProfile profile =
                profileRepository.findByUserId(user.getId())
                        .orElseThrow(() ->
                        new ResourceNotFoundException(
                                        "Patient profile not found"
                                ));

        return mapToResponse(profile);
    }

    private PatientProfileResponse mapToResponse(
            PatientHealthProfile profile) {

        User user = profile.getUser();

        return PatientProfileResponse.builder()
                .id(profile.getId())
                .userId(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .dateOfBirth(profile.getDateOfBirth())
                .gender(profile.getGender())
                .bloodGroup(profile.getBloodGroup())
                .bloodGroupSourceDocumentId(profile.getBloodGroupSourceDocumentId())
                .heightCm(profile.getHeightCm())
                .weightKg(profile.getWeightKg())
                .allergies(profile.getAllergies())
                .chronicDiseases(profile.getChronicDiseases())
                .currentMedications(
                        profile.getCurrentMedications()
                )
                .previousSurgeries(
                        profile.getPreviousSurgeries()
                )
                .emergencyContactName(
                        profile.getEmergencyContactName()
                )
                .emergencyContactPhone(
                        profile.getEmergencyContactPhone()
                )
                .emergencyContactRelation(
                        profile.getEmergencyContactRelation()
                )
                .medicalNotes(profile.getMedicalNotes())
                .createdAt(profile.getCreatedAt())
                .updatedAt(profile.getUpdatedAt())
                .build();
    }

    private void synchronizeEmergencyContact(User user, PatientHealthProfile profile,
                                             PatientProfileRequest request) {
        var contacts = emergencyContactRepository
                .findByPatientIdOrderByPrimaryContactDescIdAsc(user.getId());
        if (contacts.isEmpty()) {
            profile.setEmergencyContactName(request.getEmergencyContactName());
            profile.setEmergencyContactPhone(request.getEmergencyContactPhone());
            profile.setEmergencyContactRelation(request.getEmergencyContactRelation());
            return;
        }

        PatientEmergencyContact primary = contacts.stream()
                .filter(PatientEmergencyContact::isPrimaryContact)
                .findFirst().orElse(contacts.get(0));
        if (request.getEmergencyContactName() != null && !request.getEmergencyContactName().isBlank()) {
            primary.setContactName(request.getEmergencyContactName().trim());
        }
        if (request.getEmergencyContactPhone() != null && !request.getEmergencyContactPhone().isBlank()) {
            String phone = request.getEmergencyContactPhone().trim().replaceAll("[\\s()\\-]", "");
            if (emergencyContactRepository.existsByPatientIdAndPhoneNumberAndIdNot(
                    user.getId(), phone, primary.getId())) {
                throw new PhoneNumberAlreadyExistsException("This emergency contact phone is already saved");
            }
            primary.setPhoneNumber(phone);
        }
        if (request.getEmergencyContactRelation() != null && !request.getEmergencyContactRelation().isBlank()) {
            primary.setRelationship(request.getEmergencyContactRelation().trim());
        }
        emergencyContactRepository.save(primary);
        profile.setEmergencyContactName(primary.getContactName());
        profile.setEmergencyContactPhone(primary.getPhoneNumber());
        profile.setEmergencyContactRelation(primary.getRelationship());
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
