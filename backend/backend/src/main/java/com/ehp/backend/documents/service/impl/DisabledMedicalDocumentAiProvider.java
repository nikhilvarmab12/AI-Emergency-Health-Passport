package com.ehp.backend.documents.service.impl;

import com.ehp.backend.documents.service.MedicalDocumentAiProvider;
import org.springframework.stereotype.Component;

@Component
public class DisabledMedicalDocumentAiProvider implements MedicalDocumentAiProvider {
    @Override public boolean isAvailable() { return false; }
    @Override public String availabilityMessage() {
        return "External AI extraction is not configured. Only local, explicitly labeled text extraction is available.";
    }
}
