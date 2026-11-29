package com.insurance.rag.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Strongly typed, grounded RAG response combining Week 1 structured outputs
 * with Week 2 pgvector policy retrieval and mandatory citations.
 */
public record CoverageAssessmentDto(
        @JsonPropertyDescription("Coverage verdict strictly based on retrieved policy excerpts: COVERED, NOT_COVERED, CONDITIONALLY_COVERED, or NOT_FOUND_IN_POLICY")
        CoverageVerdict verdict,

        @JsonPropertyDescription("Exact policyId that was checked")
        String policyId,

        @JsonPropertyDescription("Exact Section title cited from the retrieved policy context (e.g., 'Section 7A: Maternity & Newborn Baby Coverage'), or null if not found")
        String citedSection,

        @JsonPropertyDescription("Page number from the retrieved policy context (e.g., 'Page 13 of 40'), or null if not present")
        String citedPage,

        @JsonPropertyDescription("Any deductible, waiting period, or monetary limit explicitly mentioned in the retrieved context, or null if none")
        String deductibleOrLimit,

        @JsonPropertyDescription("Concise 1-3 sentence factual explanation grounded ONLY in the retrieved policy excerpts")
        String explanation
) {
    public enum CoverageVerdict {
        COVERED,
        NOT_COVERED,
        CONDITIONALLY_COVERED,
        NOT_FOUND_IN_POLICY
    }
}
