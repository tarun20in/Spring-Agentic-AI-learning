package com.insurance.agent.tools;

import com.insurance.agent.model.PolicyRecord;
import com.insurance.agent.repository.ClaimsRepository;
import com.insurance.agent.service.ToolAuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Step 3 + Step 5: Read-Only @Tool methods with structured audit logging.
 */
@Component
public class InsuranceReadTools {

    private static final Logger log = LoggerFactory.getLogger(InsuranceReadTools.class);

    private final ClaimsRepository claimsRepository;
    private final ToolAuditService auditService;

    public InsuranceReadTools(ClaimsRepository claimsRepository, ToolAuditService auditService) {
        this.claimsRepository = claimsRepository;
        this.auditService = auditService;
    }

    @Tool(description = "Look up live insurance policy details including holder name, ACTIVE or LAPSED status, deductible, and coverage limit by policy ID")
    public Map<String, Object> getPolicyStatus(
            @ToolParam(description = "Exact policy ID provided by the user in format POL-XXXXX (must not be guessed)") String policyId) {

        long start = System.currentTimeMillis();
        log.info(">>> [TOOL EXECUTED] getPolicyStatus(policyId={})", policyId);

        Map<String, Object> result = claimsRepository.findPolicyById(policyId)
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

        auditService.record("READ", "getPolicyStatus", "policyId=" + policyId,
                String.valueOf(result.getOrDefault("status", "NOT_FOUND")),
                System.currentTimeMillis() - start);
        return result;
    }

    @Tool(description = "Fetch the live status, claimed amount, policy ID, and assigned adjuster for an insurance claim ID")
    public Map<String, Object> getClaimStatus(
            @ToolParam(description = "Exact claim ID provided by the user in format CLM-XXX (must not be guessed)") String claimId) {

        long start = System.currentTimeMillis();
        log.info(">>> [TOOL EXECUTED] getClaimStatus(claimId={})", claimId);

        Map<String, Object> result = claimsRepository.findClaimById(claimId)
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

        auditService.record("READ", "getClaimStatus", "claimId=" + claimId,
                String.valueOf(result.getOrDefault("status", "NOT_FOUND")),
                System.currentTimeMillis() - start);
        return result;
    }

    @Tool(description = "Calculate exact customer out-of-pocket cost vs insurer payout for a repair estimate under a specific policy ID using deterministic Java arithmetic")
    public Map<String, Object> calculateOutOfPocket(
            @ToolParam(description = "Exact policy ID provided by the user in format POL-XXXXX (must not be guessed)") String policyId,
            @ToolParam(description = "Estimated repair cost in INR as a plain number, e.g., 45000") BigDecimal repairEstimateInr) {

        long start = System.currentTimeMillis();
        log.info(">>> [TOOL EXECUTED] calculateOutOfPocket(policyId={}, repairEstimateInr={})",
                policyId, repairEstimateInr);

        PolicyRecord policy = claimsRepository.findPolicyById(policyId).orElse(null);
        if (policy == null) {
            auditService.record("READ", "calculateOutOfPocket",
                    "policyId=" + policyId + ",estimate=" + repairEstimateInr,
                    "POLICY_NOT_FOUND", System.currentTimeMillis() - start);
            return Map.of("found", false, "message", "No policy found with ID: " + policyId);
        }

        if (!"ACTIVE".equalsIgnoreCase(policy.status())) {
            auditService.record("READ", "calculateOutOfPocket",
                    "policyId=" + policyId + ",estimate=" + repairEstimateInr,
                    "LAPSED_PAYOUT_0", System.currentTimeMillis() - start);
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

        auditService.record("READ", "calculateOutOfPocket",
                "policyId=" + policyId + ",estimate=" + repairEstimateInr,
                "INSURER_PAYS_" + insurerPays, System.currentTimeMillis() - start);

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
