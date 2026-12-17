package com.ehp.backend.emergency.service.impl;

import com.ehp.backend.emergency.service.EmergencyAccessAttemptAudit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Emits fixed, data-free audit events for operational log collection. */
@Component
public class Slf4jEmergencyAccessAttemptAudit implements EmergencyAccessAttemptAudit {

    private static final Logger logger =
            LoggerFactory.getLogger(Slf4jEmergencyAccessAttemptAudit.class);

    @Override
    public void recordRejectedTokenAttempt() {
        logger.warn("Emergency access rejected: token invalid, expired, or revoked");
    }

    @Override
    public void recordMissingPatientProfile() {
        logger.error("Emergency access failed: patient profile unavailable");
    }
}
