package com.insurance.azure.service;

import com.insurance.azure.dto.AzureRagDtos.CustomerPolicyProfile;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

/**
 * Simulates the <2ms relational Policy DB lookup in the 200K-policy normalization pattern:
 * Maps 200,000 individual customer policies -> shared productWordingId + personal deductible/limit/status.
 */
@Service
public class CustomerPolicyLookupService {

    private static final Map<String, CustomerPolicyProfile> POLICY_DB = Map.of(
            "POL-88412", new CustomerPolicyProfile(
                    "POL-88412", "Rajesh Sharma", "AUTO_PLATINUM_2026", "ACTIVE", 5000, 800000),
            "POL-77301", new CustomerPolicyProfile(
                    "POL-77301", "Priya Nair", "HOME_GOLD_2026", "ACTIVE", 7500, 2500000),
            "POL-HEALTH-99", new CustomerPolicyProfile(
                    "POL-HEALTH-99", "Anjali Mehta", "HEALTH_FAMILY_2026", "ACTIVE", 0, 1500000),
            "POL-99100", new CustomerPolicyProfile(
                    "POL-99100", "Amit Verma", "AUTO_PLATINUM_2026", "LAPSED", 5000, 1000000)
    );

    public Optional<CustomerPolicyProfile> findByPolicyId(String policyId) {
        if (policyId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(POLICY_DB.get(policyId.trim().toUpperCase()));
    }
}
