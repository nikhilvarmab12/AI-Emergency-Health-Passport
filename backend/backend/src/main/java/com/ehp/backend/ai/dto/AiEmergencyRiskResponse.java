package com.ehp.backend.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiEmergencyRiskResponse {

    private String patientName;

    /** Retained for response compatibility; this application calculates no clinical score. */
    @Deprecated
    private Integer riskScore;

    /** Retained for response compatibility; no risk category is assigned by the review. */
    @Deprecated
    private String riskLevel;

    private List<String> criticalFactors;

    private List<String> informationGaps;

    private String aiAssessment;

    private List<String> recommendedActions;

    private String disclaimer;
}