package com.insurance.agent.tools;

import com.insurance.agent.repository.ClaimsRepository;
import com.insurance.agent.service.ToolAuditService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Deterministic unit tests proving financial & compliance guardrails
 * and audit recording fire 100% of the time with ZERO LLM calls.
 */
class ClaimActionToolsTest {

    @Test
    void autoApprovesActiveClaimWithin50kLimit() {
        ClaimsRepository repo = new ClaimsRepository();
        ToolAuditService audit = new ToolAuditService();
        ClaimActionTools tools = new ClaimActionTools(repo, audit);

        Map<String, Object> result = tools.requestPayoutApproval("CLM-101");

        assertThat(result.get("decision")).isEqualTo("AUTO_APPROVED_FOR_PAYOUT");
        assertThat(result.get("approvedPayoutInr")).isEqualTo(new BigDecimal("40000"));
        assertThat(repo.findClaimById("CLM-101").orElseThrow().status())
                .isEqualTo("AUTO_APPROVED_FOR_PAYOUT");
        assertThat(audit.getAllEntries()).hasSize(1);
    }

    @Test
    void escalatesActiveClaimAbove50kToHumanAdjuster() {
        ClaimsRepository repo = new ClaimsRepository();
        ToolAuditService audit = new ToolAuditService();
        ClaimActionTools tools = new ClaimActionTools(repo, audit);

        Map<String, Object> result = tools.requestPayoutApproval("CLM-104");

        assertThat(result.get("decision")).isEqualTo("PENDING_HUMAN_ADJUSTER");
        assertThat(repo.findClaimById("CLM-104").orElseThrow().status())
                .isEqualTo("PENDING_HUMAN_ADJUSTER");
        assertThat(audit.getAllEntries()).hasSize(1);
    }

    @Test
    void rejectsClaimOnLapsedPolicy() {
        ClaimsRepository repo = new ClaimsRepository();
        ToolAuditService audit = new ToolAuditService();
        ClaimActionTools tools = new ClaimActionTools(repo, audit);

        Map<String, Object> result = tools.requestPayoutApproval("CLM-103");

        assertThat(result.get("decision")).isEqualTo("REJECTED_POLICY_LAPSED");
        assertThat(result.get("approvedPayoutInr")).isEqualTo(BigDecimal.ZERO);
        assertThat(repo.findClaimById("CLM-103").orElseThrow().status())
                .isEqualTo("REJECTED_POLICY_LAPSED");
        assertThat(audit.getAllEntries()).hasSize(1);
    }
}
