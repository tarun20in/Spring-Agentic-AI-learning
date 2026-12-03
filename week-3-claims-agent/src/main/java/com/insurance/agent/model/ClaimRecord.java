package com.insurance.agent.model;

import java.math.BigDecimal;

public record ClaimRecord(
        String claimId,
        String policyId,
        String claimantName,
        BigDecimal claimedAmountInr,
        String status,
        String assignedAdjuster,
        String summary
) {}
