package com.insurance.agent.tools;

import com.insurance.agent.model.ClaimRecord;
import com.insurance.agent.model.PolicyRecord;
import com.insurance.agent.repository.ClaimsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Step 4: Write / Action @Tool methods — strictly segregated from
 * InsuranceReadTools.
 *
 * Enterprise Guardrail:
 * The LLM can REQUEST a payout decision by calling this tool,
 * but deterministic Java code ALWAYS enforces financial & compliance limits:
 * 1) LAPSED policy -> REJECTED_POLICY_LAPSED
 * 2) Amount > 50,000 -> PENDING_HUMAN_ADJUSTER (Human-in-the-Loop)
 * 3) ACTIVE & <=50,000 -> AUTO_APPROVED_FOR_PAYOUT
 */
@Component
public class ClaimActionTools {

    private static final Logger log = LoggerFactory.getLogger(ClaimActionTools.class);
    private static final BigDecimal AUTO_APPROVAL_LIMIT_INR = new BigDecimal("50000");

    private final ClaimsRepository claimsRepository;

    public ClaimActionTools(ClaimsRepository claimsRepository) {
        this.claimsRepository = claimsRepository;
    }

    @Tool(description = "Submit a claim for payout approval. Requires an explicit claimId provided by the user. Enforces enterprise guardrails: rejects lapsed policies, escalates claims above 50,000 INR to a human adjuster, and auto-approves eligible active claims up to 50,000 INR.")
    public Map<String, Object> requestPayoutApproval(
            @ToolParam(description = "Exact claim ID provided by the user in format CLM-XXX (must not be guessed)") String claimId) {

        log.info(">>> [WRITE TOOL EXECUTED] requestPayoutApproval(claimId={})", claimId);

        if (claimId == null || !claimId.trim().toUpperCase().matches("^CLM-\\d{3,6}$")) {
            return Map.of(
                    "found", false,
                    "message", "Invalid or missing Claim ID. Please ask the customer for a valid Claim ID (format CLM-XXX)."
            );
        }

        ClaimRecord claim = claimsRepository.findClaimById(claimId).orElse(null);
        if (claim == null) {
            return Map.of("found", false, "message", "No claim found with ID: " + claimId);
        }

        PolicyRecord policy = claimsRepository.findPolicyById(claim.policyId()).orElse(null);
        if (policy == null) {
            return Map.of("found", false, "message", "Associated policy not found: " + claim.policyId());
        }

        // Guardrail 1: Never pay out a lapsed / inactive policy
        if (!"ACTIVE".equalsIgnoreCase(policy.status())) {
            ClaimRecord rejected = updateStatus(claim, "REJECTED_POLICY_LAPSED");
            return Map.of(
                    "found", true,
                    "claimId", rejected.claimId(),
                    "policyId", policy.policyId(),
                    "policyStatus", policy.status(),
                    "decision", rejected.status(),
                    "approvedPayoutInr", BigDecimal.ZERO,
                    "reason", "Payout rejected: policy " + policy.policyId() + " is " + policy.status() + ".");
        }

        // Guardrail 2: Human-in-the-Loop mandatory above INR 50,000
        if (claim.claimedAmountInr().compareTo(AUTO_APPROVAL_LIMIT_INR) > 0) {
            ClaimRecord escalated = updateStatus(claim, "PENDING_HUMAN_ADJUSTER");
            return Map.of(
                    "found", true,
                    "claimId", escalated.claimId(),
                    "policyId", policy.policyId(),
                    "claimedAmountInr", claim.claimedAmountInr(),
                    "autoApprovalLimitInr", AUTO_APPROVAL_LIMIT_INR,
                    "decision", escalated.status(),
                    "assignedAdjuster", escalated.assignedAdjuster(),
                    "reason", "Claimed amount (" + claim.claimedAmountInr()
                            + " INR) exceeds the 50,000 INR auto-approval limit. Routed to human adjuster "
                            + escalated.assignedAdjuster() + " for manual review.");
        }

        // Guardrail 3: Eligible for safe auto-approval (ACTIVE policy & <= 50,000 INR)
        BigDecimal netPayout = claim.claimedAmountInr().subtract(policy.deductibleInr()).max(BigDecimal.ZERO);
        ClaimRecord approved = updateStatus(claim, "AUTO_APPROVED_FOR_PAYOUT");
        return Map.of(
                "found", true,
                "claimId", approved.claimId(),
                "policyId", policy.policyId(),
                "claimedAmountInr", claim.claimedAmountInr(),
                "deductibleInr", policy.deductibleInr(),
                "approvedPayoutInr", netPayout,
                "decision", approved.status(),
                "reason", "Policy is ACTIVE and claim is within the 50,000 INR auto-approval threshold.");
    }

    private ClaimRecord updateStatus(ClaimRecord claim, String newStatus) {
        ClaimRecord updated = new ClaimRecord(
                claim.claimId(),
                claim.policyId(),
                claim.claimantName(),
                claim.claimedAmountInr(),
                newStatus,
                claim.assignedAdjuster(),
                claim.summary());
        return claimsRepository.saveClaim(updated);
    }
}
