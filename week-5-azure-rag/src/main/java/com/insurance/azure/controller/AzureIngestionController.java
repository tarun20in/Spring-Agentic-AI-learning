package com.insurance.azure.controller;

import com.insurance.azure.service.AzurePolicyIngestionService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/azure")
public class AzureIngestionController {

    private final AzurePolicyIngestionService ingestionService;

    public AzureIngestionController(AzurePolicyIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/ingest")
    public Map<String, Object> ingestPolicies() throws IOException {
        return ingestionService.ingestNormalizedWordings();
    }
}
