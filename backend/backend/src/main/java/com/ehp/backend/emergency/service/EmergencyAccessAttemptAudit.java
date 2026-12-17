package com.ehp.backend.emergency.service;

/** Records rejected emergency access attempts without retaining request data. */
public interface EmergencyAccessAttemptAudit {

    void recordRejectedTokenAttempt();

    void recordMissingPatientProfile();
}
