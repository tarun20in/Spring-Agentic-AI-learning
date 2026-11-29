package com.insurance.ai.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.math.BigDecimal;
import java.util.List;

/**
 * Strongly typed contract returned by the LLM via Spring AI's BeanOutputConverter.
 * Every @JsonPropertyDescription becomes part of the JSON Schema sent to the model.
 */
public record ClaimIntakeDto(
        @JsonPropertyDescription("Insurance policy number exactly as written (e.g., POL-88412), or null if not stated")
        String policyNumber,

        @JsonPropertyDescription("Full name of the claimant/policyholder, or null if not stated")
        String claimantName,

        @JsonPropertyDescription("Date of incident in YYYY-MM-DD format if explicitly stated, otherwise null")
        String incidentDate,

        @JsonPropertyDescription("Category of insurance claim: AUTO, HOME, HEALTH, or OTHER")
        ClaimType claimType,

        @JsonPropertyDescription("Numeric estimated loss amount only (no commas or currency symbols), or null if not stated")
        BigDecimal estimatedLossAmount,

        @JsonPropertyDescription("3-letter ISO currency code (e.g., INR for rupees, USD for dollars), or null if not stated")
        String currency,

        @JsonPropertyDescription("Concise 1-2 sentence factual summary of the incident")
        String incidentSummary,

        @JsonPropertyDescription("List of specific damaged items or parts mentioned; empty list if none")
        List<String> damagedItems,

        @JsonPropertyDescription("true ONLY if a bodily injury is explicitly mentioned; otherwise false")
        boolean injuryReported
) {
    public enum ClaimType {
        AUTO, HOME, HEALTH, OTHER
    }
}
