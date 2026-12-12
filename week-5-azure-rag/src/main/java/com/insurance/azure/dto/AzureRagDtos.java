package com.insurance.azure.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AzureRagDtos {

    private AzureRagDtos() {}

    public record CustomerPolicyProfile(
            String policyId,
            String holderName,
            String productWordingId,
            String status,
            int deductibleInr,
            int sumInsuredInr
    ) {}

    public record AzureSearchMatchDto(
            String id,
            String productWordingId,
            Object pageNumber,
            Double score,
            String content
    ) {}

    public record AzureAskRequest(
            @NotBlank(message = "policyId is required")
            @Pattern(regexp = "^[A-Z0-9-]{3,30}$", message = "policyId must contain only uppercase letters, digits, and hyphens")
            String policyId,

            @NotBlank(message = "question is required")
            @Size(max = 1000, message = "question cannot exceed 1000 characters")
            String question
    ) {}

    public record AzureCoverageAnswerDto(
            @JsonPropertyDescription("Coverage verdict based strictly on retrieved policy excerpts and customer policy status: COVERED, NOT_COVERED, CONDITIONALLY_COVERED, or NOT_FOUND_IN_POLICY")
            CoverageVerdict verdict,

            @JsonPropertyDescription("Customer policyId evaluated")
            String policyId,

            @JsonPropertyDescription("Shared productWordingId searched in Azure AI Search")
            String productWordingId,

            @JsonPropertyDescription("Exact Section title cited from the retrieved policy excerpts, or null if not found")
            String citedSection,

            @JsonPropertyDescription("Page number from the retrieved policy excerpts (e.g., 'Page 13 of 40'), or null if not applicable")
            String citedPage,

            @JsonPropertyDescription("Customer's personal deductible or sub-limit applicable to this question, or null if none")
            String customerDeductibleOrLimit,

            @JsonPropertyDescription("Concise 1-3 sentence factual explanation grounded ONLY in retrieved excerpts and customer policy facts")
            String explanation
    ) {
        public enum CoverageVerdict {
            COVERED,
            NOT_COVERED,
            CONDITIONALLY_COVERED,
            NOT_FOUND_IN_POLICY
        }
    }
}
