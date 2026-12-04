package com.insurance.agent.tools;

import com.insurance.agent.repository.ClaimsRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Deterministic unit tests proving financial & compliance guardrails
 * fire 100% of the time with ZERO LLM calls.
 */
class ClaimActionToolsTest {

    @Test
    void autoApprovesActiveClaimWithin50kLimit() {
        ClaimsRepository repo = new ClaimsRepository();
        ClaimActionTools tools = new ClaimActionTools(repo);

        Map<String, Object> result = tools.requestPayoutApproval("CLM-101");

        assertThat(result.get("decision")).isEqualTo("AUTO_APPROVED_FOR_PAYOUT");
        assertThat(result.get("approvedPayoutInr")).isEqualTo(new BigDecimal("40000"));
        assertThat(repo.findClaimById("CLM-101").orElseThrow().status())
                .isEqualTo("AUTO_APPROVED_FOR_PAYOUT");
    }

    @Test
    void escalatesActiveClaimAbove50kToHumanAdjuster() {
        ClaimsRepository repo = new ClaimsRepository();
        ClaimActionTools tools = new ClaimActionTools(repo);

        Map<String, Object> result = tools.requestPayoutApproval("CLM-104");

        assertThat(result.get("decision")).isEqualTo("PENDING_HUMAN_ADJUSTER");
        assertThat(repo.findClaimById("CLM-104").orElseThrow().status())
                .isEqualTo("PENDING_HUMAN_ADJUSTER");
    }

    @Test
    void rejectsClaimOnLapsedPolicy() {
        ClaimsRepository repo = new ClaimsRepository();
        ClaimActionTools tools = new ClaimActionTools(repo);

        Map<String, Object> result = tools.requestPayoutApproval("CLM-103");

        assertThat(result.get("decision")).isEqualTo("REJECTED_POLICY_LAPSED");
        assertThat(result.get("approvedPayoutInr")).isEqualTo(BigDecimal.ZERO);
        assertThat(repo.findClaimById("CLM-103").orElseThrow().status())
                .isEqualTo("REJECTED_POLICY_LAPSED");
    }
}
