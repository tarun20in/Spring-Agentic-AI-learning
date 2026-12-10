package com.insurance.governance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.List;

public final class FraudScoreDto {

    private FraudScoreDto() {}

    public record FraudScoreRequest(
            @JsonProperty("policy_age_days") @Min(0) int policyAgeDays,
            @JsonProperty("claim_amount_inr") @Min(0) double claimAmountInr,
            @JsonProperty("prior_claims_count") @Min(0) int priorClaimsCount,
            @JsonProperty("incident_hour") @Min(0) @Max(23) int incidentHour,
            @JsonProperty("police_report_filed") @Min(0) @Max(1) int policeReportFiled,
            @JsonProperty("high_risk_garage") @Min(0) @Max(1) int highRiskGarage,
            @JsonProperty("vehicle_age_years") @Min(0) int vehicleAgeYears,
            @JsonProperty("injury_claimed") @Min(0) @Max(1) int injuryClaimed
    ) {}

    public record ShapAttribution(
            String feature,
            Object value,
            double shapImpact,
            String direction
    ) {}

    public record FraudScoreResponse(
            double fraudProbability,
            String riskTier,
            double inferenceMs,
            List<ShapAttribution> topShapReasons
    ) {}
}
