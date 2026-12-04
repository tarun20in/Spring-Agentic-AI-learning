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
 * Step 3: Read-Only @Tool methods.
 * Architect rule: separate READ-ONLY tools from WRITE/ACTION tools,
 * and ALWAYS do financial math in deterministic Java instead of letting the LLM calculate!
 */
@Component
public class InsuranceReadTools {

    private static final Logger log = LoggerFactory.getLogger(InsuranceReadTools.class);

    private final ClaimsRepository claimsRepository;

    public InsuranceReadTools(ClaimsRepository claimsRepository) {
        this.claimsRepository = claimsRepository;
    }

    @Tool(description = "Look up live insurance policy details including holder name, ACTIVE or LAPSED status, deductible, and coverage limit by policy ID")
    public Map<String, Object> getPolicyStatus(
            @ToolParam(description = "Exact policy ID provided by the user in format POL-XXXXX (must not be guessed)") String policyId) {

        log.info(">>> [TOOL EXECUTED] getPolicyStatus(policyId={})", policyId);

        return claimsRepository.findPolicyById(policyId)
                .<Map<String, Object>>map(p -> Map.of(
                        "found", true,
                        "policyId", p.policyId(),
                        "holderName", p.holderName(),
                        "policyType", p.policyType(),
                        "status", p.status(),
                        "deductibleInr", p.deductibleInr(),
                        "coverageLimitInr", p.coverageLimitInr()
                ))
                .orElseGet(() -> Map.of(
                        "found", false,
                        "message", "No policy found with ID: " + policyId
                ));
    }

    @Tool(description = "Fetch the live status, claimed amount, policy ID, and assigned adjuster for an insurance claim ID")
    public Map<String, Object> getClaimStatus(
            @ToolParam(description = "Exact claim ID provided by the user in format CLM-XXX (must not be guessed)") String claimId) {

        log.info(">>> [TOOL EXECUTED] getClaimStatus(claimId={})", claimId);

        return claimsRepository.findClaimById(claimId)
                .<Map<String, Object>>map(c -> Map.of(
                        "found", true,
                        "claimId", c.claimId(),
                        "policyId", c.policyId(),
                        "claimantName", c.claimantName(),
                        "claimedAmountInr", c.claimedAmountInr(),
                        "status", c.status(),
                        "assignedAdjuster", c.assignedAdjuster(),
                        "summary", c.summary()
                ))
                .orElseGet(() -> Map.of(
                        "found", false,
                        "message", "No claim found with ID: " + claimId
                ));
    }

    @Tool(description = "Calculate exact customer out-of-pocket cost vs insurer payout for a repair estimate under a specific policy ID using deterministic Java arithmetic")
    public Map<String, Object> calculateOutOfPocket(
            @ToolParam(description = "Insurance policy identifier, e.g., POL-88412") String policyId,
            @ToolParam(description = "Estimated repair cost in INR as a plain number, e.g., 45000") BigDecimal repairEstimateInr) {

        log.info(">>> [TOOL EXECUTED] calculateOutOfPocket(policyId={}, repairEstimateInr={})",
                policyId, repairEstimateInr);

        PolicyRecord policy = claimsRepository.findPolicyById(policyId).orElse(null);
        if (policy == null) {
            return Map.of("found", false, "message", "No policy found with ID: " + policyId);
        }

        if (!"ACTIVE".equalsIgnoreCase(policy.status())) {
            return Map.of(
                    "found", true,
                    "policyId", policy.policyId(),
                    "policyStatus", policy.status(),
                    "customerPaysInr", repairEstimateInr,
                    "insurerPaysInr", BigDecimal.ZERO,
                    "note", "Policy is " + policy.status() + " — insurer payout is 0 INR."
            );
        }

        BigDecimal customerPays = repairEstimateInr.min(policy.deductibleInr());
        BigDecimal insurerPays = repairEstimateInr.subtract(customerPays).max(BigDecimal.ZERO);

        return Map.of(
                "found", true,
                "policyId", policy.policyId(),
                "policyStatus", policy.status(),
                "repairEstimateInr", repairEstimateInr,
                "deductibleInr", policy.deductibleInr(),
                "customerPaysInr", customerPays,
                "insurerPaysInr", insurerPays
        );
    }
}
