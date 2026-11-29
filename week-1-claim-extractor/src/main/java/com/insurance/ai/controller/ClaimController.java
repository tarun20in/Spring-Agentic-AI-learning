package com.insurance.ai.controller;

import com.insurance.ai.dto.ClaimExtractionResponse;
import com.insurance.ai.dto.ClaimIntakeDto;
import com.insurance.ai.service.ClaimIntakeService;
import com.insurance.ai.service.ClaimValidationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/claims")
public class ClaimController {

    private final ClaimIntakeService claimIntakeService;
    private final ClaimValidationService claimValidationService;

    public ClaimController(ClaimIntakeService claimIntakeService,
                           ClaimValidationService claimValidationService) {
        this.claimIntakeService = claimIntakeService;
        this.claimValidationService = claimValidationService;
    }

    // Input guardrails: reject blank input and cap length to prevent token-bomb DoS attacks
    public record RawClaimRequest(
            @NotBlank(message = "Claim message must not be blank")
            @Size(max = 4000, message = "Claim message cannot exceed 4000 characters")
            String message
    ) {}

    // Step 3 endpoint: returns free-form bulleted text
    @PostMapping("/analyze")
    public Map<String, String> analyze(@Valid @RequestBody RawClaimRequest request) {
        String analysis = claimIntakeService.analyzeRawClaim(request.message());
        return Map.of("analysis", analysis);
    }

    // Step 5 hardened endpoint: LLM extraction + deterministic Java validation & triage
    @PostMapping("/extract")
    public ClaimExtractionResponse extract(@Valid @RequestBody RawClaimRequest request) {
        ClaimIntakeDto extracted = claimIntakeService.extractClaim(request.message());
        return claimValidationService.validateAndTriage(extracted);
    }
}
