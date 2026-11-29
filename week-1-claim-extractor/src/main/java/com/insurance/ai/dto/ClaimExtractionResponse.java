package com.insurance.ai.dto;

import java.util.List;

/**
 * Production API wrapper: combines the LLM's probabilistic extraction
 * with deterministic Java business-rule validation and triage status.
 */
public record ClaimExtractionResponse(
        IntakeStatus status,
        ClaimIntakeDto claim,
        List<String> reviewNotes
) {
    public enum IntakeStatus {
        READY_FOR_PROCESSING,
        NEEDS_INFO,
        NEEDS_HUMAN_REVIEW
    }
}
