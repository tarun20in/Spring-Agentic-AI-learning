package com.insurance.governance.controller;

import com.insurance.governance.dto.FraudScoreDto.FraudScoreRequest;
import com.insurance.governance.dto.FraudScoreDto.FraudScoreResponse;
import com.insurance.governance.service.FraudScoringClient;
import com.insurance.governance.service.GovernedClaimService;
import com.insurance.governance.service.GovernedClaimService.GovernedSummaryResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/governance")
public class GovernanceController {

    private final GovernedClaimService governedClaimService;
    private final FraudScoringClient fraudScoringClient;

    public GovernanceController(GovernedClaimService governedClaimService,
                                FraudScoringClient fraudScoringClient) {
        this.governedClaimService = governedClaimService;
        this.fraudScoringClient = fraudScoringClient;
    }

    public record ClaimMessageRequest(
            @NotBlank(message = "message must not be blank")
            @Size(max = 4000, message = "message cannot exceed 4000 characters")
            String message
    ) {}

    @PostMapping("/summarize")
    public GovernedSummaryResponse summarize(@Valid @RequestBody ClaimMessageRequest request) {
        return governedClaimService.summarizeSafely(request.message());
    }

    // Step 5 Hybrid Endpoint: Java Spring Boot (:8083) -> Python XGBoost + SHAP (:8000)
    @PostMapping("/score-fraud")
    public FraudScoreResponse scoreFraud(@Valid @RequestBody FraudScoreRequest request) {
        return fraudScoringClient.scoreFraud(request);
    }
}
