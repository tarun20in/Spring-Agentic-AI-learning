package com.insurance.rag.controller;

import com.insurance.rag.dto.CoverageAssessmentDto;
import com.insurance.rag.service.PolicyRagService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rag")
public class PolicyRagController {

    private final PolicyRagService ragService;

    public PolicyRagController(PolicyRagService ragService) {
        this.ragService = ragService;
    }

    // Strict @Pattern on policyId prevents filter-expression injection!
    public record CoverageQuestionRequest(
            @NotBlank(message = "policyId is required")
            @Pattern(regexp = "^[A-Z0-9-]{3,30}$", message = "policyId must contain only uppercase letters, digits, and hyphens")
            String policyId,

            @NotBlank(message = "question is required")
            @Size(max = 1000, message = "question cannot exceed 1000 characters")
            String question
    ) {}

    @PostMapping("/ask")
    public CoverageAssessmentDto askPolicy(@Valid @RequestBody CoverageQuestionRequest request) {
        return ragService.checkCoverage(request.policyId(), request.question());
    }
}
