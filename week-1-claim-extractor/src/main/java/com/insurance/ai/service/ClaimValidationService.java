package com.insurance.ai.service;

import com.insurance.ai.dto.ClaimExtractionResponse;
import com.insurance.ai.dto.ClaimExtractionResponse.IntakeStatus;
import com.insurance.ai.dto.ClaimIntakeDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Pure deterministic Java business rules (NO AI here).
 * Enterprise rule: LLM extracts data; Java enforces policy, compliance, and escalation rules.
 */
@Service
public class ClaimValidationService {

    private static final Pattern POLICY_PATTERN = Pattern.compile("^POL-\\d{4,10}$");
    private static final BigDecimal HIGH_VALUE_THRESHOLD = new BigDecimal("100000");

    public ClaimExtractionResponse validateAndTriage(ClaimIntakeDto claim) {
        List<String> notes = new ArrayList<>();
        boolean needsHumanReview = false;
        boolean needsInfo = false;

        // 1. Policy number presence & format check
        if (claim.policyNumber() == null || claim.policyNumber().isBlank()) {
            notes.add("Missing policy number — follow up with claimant.");
            needsInfo = true;
        } else if (!POLICY_PATTERN.matcher(claim.policyNumber().trim()).matches()) {
            notes.add("Policy number '" + claim.policyNumber() + "' does not match expected format POL-XXXXX.");
            needsInfo = true;
        }

        // 2. ISO date sanity check (guards against LLM returning "yesterday" or invalid dates)
        if (claim.incidentDate() == null || claim.incidentDate().isBlank()) {
            notes.add("Missing incident date — follow up with claimant.");
            needsInfo = true;
        } else {
            try {
                LocalDate parsed = LocalDate.parse(claim.incidentDate());
                if (parsed.isAfter(LocalDate.now())) {
                    notes.add("Incident date " + parsed + " is in the future — flag for review.");
                    needsHumanReview = true;
                }
            } catch (DateTimeParseException ex) {
                notes.add("Incident date '" + claim.incidentDate() + "' is not a valid YYYY-MM-DD date.");
                needsInfo = true;
            }
        }

        // 3. Mandatory human escalation for bodily injury
        if (claim.injuryReported()) {
            notes.add("Bodily injury reported — mandatory escalation to human adjuster.");
            needsHumanReview = true;
        }

        // 4. Financial sanity & high-value escalation
        if (claim.estimatedLossAmount() != null) {
            if (claim.estimatedLossAmount().compareTo(BigDecimal.ZERO) < 0) {
                notes.add("Negative estimated loss amount — invalid extraction, requires human review.");
                needsHumanReview = true;
            } else if (claim.estimatedLossAmount().compareTo(HIGH_VALUE_THRESHOLD) > 0) {
                notes.add("Estimated loss exceeds 100,000 threshold — escalate to senior adjuster.");
                needsHumanReview = true;
            }
        }

        IntakeStatus status;
        if (needsHumanReview) {
            status = IntakeStatus.NEEDS_HUMAN_REVIEW;
        } else if (needsInfo) {
            status = IntakeStatus.NEEDS_INFO;
        } else {
            status = IntakeStatus.READY_FOR_PROCESSING;
        }

        return new ClaimExtractionResponse(status, claim, List.copyOf(notes));
    }
}
