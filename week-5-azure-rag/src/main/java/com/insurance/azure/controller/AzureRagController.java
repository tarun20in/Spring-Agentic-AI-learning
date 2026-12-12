package com.insurance.azure.controller;

import com.insurance.azure.dto.AzureRagDtos.AzureAskRequest;
import com.insurance.azure.dto.AzureRagDtos.AzureCoverageAnswerDto;
import com.insurance.azure.dto.AzureRagDtos.AzureSearchMatchDto;
import com.insurance.azure.service.AzurePolicyRagService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/azure")
public class AzureRagController {

    private final AzurePolicyRagService ragService;

    public AzureRagController(AzurePolicyRagService ragService) {
        this.ragService = ragService;
    }

    @GetMapping("/search")
    public List<AzureSearchMatchDto> search(
            @RequestParam String query,
            @RequestParam(required = false) String productWordingId,
            @RequestParam(defaultValue = "3") int topK,
            @RequestParam(defaultValue = "0.5") double minScore) {
        return ragService.search(query, productWordingId, topK, minScore);
    }

    @PostMapping("/ask")
    public AzureCoverageAnswerDto askPolicy(@Valid @RequestBody AzureAskRequest request) {
        return ragService.askPolicy(request.policyId(), request.question());
    }
}
