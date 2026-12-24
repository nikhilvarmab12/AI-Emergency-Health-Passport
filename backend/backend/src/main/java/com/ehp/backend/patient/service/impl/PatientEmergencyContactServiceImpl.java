package com.ehp.backend.patient.service.impl;

import com.ehp.backend.common.exception.PhoneNumberAlreadyExistsException;
import com.ehp.backend.common.exception.ResourceNotFoundException;
import com.ehp.backend.patient.dto.PatientEmergencyContactRequest;
import com.ehp.backend.patient.dto.PatientEmergencyContactResponse;
import com.ehp.backend.patient.entity.PatientEmergencyContact;
import com.ehp.backend.patient.entity.PatientHealthProfile;
import com.ehp.backend.patient.repository.PatientEmergencyContactRepository;
import com.ehp.backend.patient.repository.PatientHealthProfileRepository;
import com.ehp.backend.patient.service.PatientEmergencyContactService;
import com.ehp.backend.user.entity.User;
import com.ehp.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PatientEmergencyContactServiceImpl implements PatientEmergencyContactService {
    private final PatientEmergencyContactRepository contacts;
    private final PatientHealthProfileRepository profiles;
    private final UserRepository users;

    @Override @Transactional(readOnly = true)
    public List<PatientEmergencyContactResponse> list(String email) {
        User owner = owner(email);
        List<PatientEmergencyContact> stored = contacts.findByPatientIdOrderByPrimaryContactDescIdAsc(owner.getId());
        if (!stored.isEmpty()) return stored.stream().map(this::toResponse).toList();

        return profiles.findByUserId(owner.getId())
                .filter(profile -> hasLegacyContact(profile))
                .map(profile -> List.of(PatientEmergencyContactResponse.builder()
                        .id(null).contactName(profile.getEmergencyContactName())
                        .phoneNumber(profile.getEmergencyContactPhone())
                        .relationship(profile.getEmergencyContactRelation())
                        .primaryContact(true).legacyProfileContact(true).build()))
                .orElseGet(List::of);
    }

    @Override @Transactional
    public PatientEmergencyContactResponse create(String email, PatientEmergencyContactRequest request) {
        User owner = ownerForUpdate(email);
        String phone = normalizePhone(request.getPhoneNumber());
        if (contacts.existsByPatientIdAndPhoneNumber(owner.getId(), phone)) {
            throw new PhoneNumberAlreadyExistsException("This emergency contact phone is already saved");
        }
        List<PatientEmergencyContact> existing = contacts.findByPatientIdOrderByPrimaryContactDescIdAsc(owner.getId());
        PatientEmergencyContact contact = new PatientEmergencyContact();
        contact.setPatient(owner);
        apply(contact, request);
        contact.setPrimaryContact(request.isPrimaryContact() || existing.isEmpty());
        if (contact.isPrimaryContact()) {
            clearPrimary(existing);
            contacts.saveAllAndFlush(existing);
        }
        PatientEmergencyContact saved = contacts.save(contact);
        syncProfile(owner.getId(), saved);
        return toResponse(saved);
    }

    @Override @Transactional
    public PatientEmergencyContactResponse update(String email, Long id, PatientEmergencyContactRequest request) {
        User owner = ownerForUpdate(email);
        PatientEmergencyContact contact = contacts.findByIdAndPatientId(id, owner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Emergency contact not found"));
        String phone = normalizePhone(request.getPhoneNumber());
        if (contacts.existsByPatientIdAndPhoneNumberAndIdNot(owner.getId(), phone, id)) {
            throw new PhoneNumberAlreadyExistsException("This emergency contact phone is already saved");
        }
        List<PatientEmergencyContact> all = contacts.findByPatientIdOrderByPrimaryContactDescIdAsc(owner.getId());
        apply(contact, request);
        if (request.isPrimaryContact()) {
            clearPrimary(all);
            contacts.saveAllAndFlush(all);
            contact.setPrimaryContact(true);
        } else if (contact.isPrimaryContact() && all.size() > 1) {
            contact.setPrimaryContact(false);
            contacts.saveAllAndFlush(all);
            all.stream().filter(other -> !other.getId().equals(id)).findFirst().ifPresent(other -> {
                other.setPrimaryContact(true);
                contacts.save(other);
            });
        }
        PatientEmergencyContact saved = contacts.save(contact);
        syncProfile(owner.getId(), primaryAfter(all, saved));
        return toResponse(saved);
    }

    @Override @Transactional
    public void delete(String email, Long id) {
        User owner = ownerForUpdate(email);
        List<PatientEmergencyContact> all = contacts.findByPatientIdOrderByPrimaryContactDescIdAsc(owner.getId());
        if (id == 0 && all.isEmpty()) {
            syncProfile(owner.getId(), null);
            return;
        }
        PatientEmergencyContact contact = contacts.findByIdAndPatientId(id, owner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Emergency contact not found"));
        boolean wasPrimary = contact.isPrimaryContact();
        contacts.delete(contact);
        contacts.flush();
        all.removeIf(existing -> existing.getId().equals(id));
        if (wasPrimary && !all.isEmpty()) {
            all.get(0).setPrimaryContact(true);
            contacts.save(all.get(0));
        }
        if (wasPrimary || all.isEmpty()) {
            syncProfile(owner.getId(), all.isEmpty() ? null : all.get(0));
        }
    }

    private User owner(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private User ownerForUpdate(String email) {
        return users.findByEmailForUpdate(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void apply(PatientEmergencyContact c, PatientEmergencyContactRequest r) {
        c.setContactName(r.getContactName().trim());
        c.setRelationship(r.getRelationship().trim());
        c.setPhoneNumber(normalizePhone(r.getPhoneNumber()));
        c.setEmail(r.getEmail() == null || r.getEmail().isBlank() ? null : r.getEmail().trim());
    }

    private void clearPrimary(List<PatientEmergencyContact> rows) {
        rows.forEach(row -> row.setPrimaryContact(false));
    }

    private PatientEmergencyContact primaryAfter(List<PatientEmergencyContact> rows, PatientEmergencyContact saved) {
        return rows.stream().filter(PatientEmergencyContact::isPrimaryContact).findFirst()
                .orElse(saved.isPrimaryContact() ? saved : null);
    }

    private void syncProfile(Long userId, PatientEmergencyContact primary) {
        profiles.findByUserId(userId).ifPresent(profile -> {
            profile.setEmergencyContactName(primary == null ? null : primary.getContactName());
            profile.setEmergencyContactPhone(primary == null ? null : primary.getPhoneNumber());
            profile.setEmergencyContactRelation(primary == null ? null : primary.getRelationship());
            profiles.save(profile);
        });
    }

    private boolean hasLegacyContact(PatientHealthProfile profile) {
        return profile.getEmergencyContactName() != null && !profile.getEmergencyContactName().isBlank()
                || profile.getEmergencyContactPhone() != null && !profile.getEmergencyContactPhone().isBlank();
    }

    private String normalizePhone(String value) {
        return value.trim().replaceAll("[\\s()\\-]", "");
    }

    private PatientEmergencyContactResponse toResponse(PatientEmergencyContact c) {
        return PatientEmergencyContactResponse.builder().id(c.getId()).contactName(c.getContactName())
                .relationship(c.getRelationship()).phoneNumber(c.getPhoneNumber()).email(c.getEmail())
                .primaryContact(c.isPrimaryContact()).legacyProfileContact(false).createdAt(c.getCreatedAt()).build();
    }
}
