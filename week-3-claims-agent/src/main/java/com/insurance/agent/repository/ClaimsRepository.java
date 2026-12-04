package com.insurance.agent.repository;

import com.insurance.agent.model.ClaimRecord;
import com.insurance.agent.model.PolicyRecord;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulated core transactional insurance database (in production: JPA / Oracle
 * / PostgreSQL).
 * Seeded with the same personas from Week 1 & Week 2 so all 3 weeks tell one
 * cohesive story.
 */
@Repository
public class ClaimsRepository {

    private final Map<String, PolicyRecord> policies = new ConcurrentHashMap<>();
    private final Map<String, ClaimRecord> claims = new ConcurrentHashMap<>();

    public ClaimsRepository() {
        policies.put("POL-88412", new PolicyRecord(
                "POL-88412", "Rajesh Sharma", "AUTO", "ACTIVE",
                new BigDecimal("5000"), new BigDecimal("800000")));

        policies.put("POL-77301", new PolicyRecord(
                "POL-77301", "Priya Nair", "HOME", "ACTIVE",
                new BigDecimal("7500"), new BigDecimal("2500000")));

        policies.put("POL-99100", new PolicyRecord(
                "POL-99100", "Amit Verma", "AUTO", "LAPSED",
                new BigDecimal("5000"), new BigDecimal("1000000")));

        claims.put("CLM-101", new ClaimRecord(
                "CLM-101", "POL-88412", "Rajesh Sharma",
                new BigDecimal("45000"), "PENDING_SURVEYOR", "Meera Joshi",
                "Storm tree branch shattered Honda City windshield and dented hood."));

        claims.put("CLM-102", new ClaimRecord(
                "CLM-102", "POL-77301", "Priya Nair",
                new BigDecimal("35000"), "APPROVED_FOR_PAYOUT", "Vikram Rao",
                "Burst kitchen pipe damaged wooden cabinets and dishwasher."));

        claims.put("CLM-103", new ClaimRecord(
                "CLM-103", "POL-99100", "Amit Verma",
                new BigDecimal("250000"), "ESCALATED_SENIOR_ADJUSTER", "Ananya Deshmukh",
                "Expressway rear-end collision with passenger shoulder injury."));

        claims.put("CLM-104", new ClaimRecord(
                "CLM-104", "POL-88412", "Rajesh Sharma",
                new BigDecimal("120000"), "UNDER_REVIEW", "Meera Joshi",
                "Major front-end collision requiring bumper, radiator, and headlight assembly replacement."));
    }

    public Optional<PolicyRecord> findPolicyById(String policyId) {
        if (policyId == null)
            return Optional.empty();
        return Optional.ofNullable(policies.get(policyId.trim().toUpperCase()));
    }

    public Optional<ClaimRecord> findClaimById(String claimId) {
        if (claimId == null)
            return Optional.empty();
        return Optional.ofNullable(claims.get(claimId.trim().toUpperCase()));
    }

    public ClaimRecord saveClaim(ClaimRecord updated) {
        claims.put(updated.claimId(), updated);
        return updated;
    }

    public Collection<PolicyRecord> findAllPolicies() {
        return policies.values();
    }

    public Collection<ClaimRecord> findAllClaims() {
        return claims.values();
    }
}
