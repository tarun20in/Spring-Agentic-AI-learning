package com.insurance.agent.model;

import java.math.BigDecimal;

public record PolicyRecord(
        String policyId,
        String holderName,
        String policyType,
        String status,
        BigDecimal deductibleInr,
        BigDecimal coverageLimitInr
) {}
