package com.insurance.rag.controller;

import com.insurance.rag.service.PolicyIngestionService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/rag")
public class PolicyIngestionController {

    private final PolicyIngestionService ingestionService;

    public PolicyIngestionController(PolicyIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/ingest")
    public Map<String, Object> ingestPolicies() throws IOException {
        return ingestionService.ingestSamplePolicies();
    }
}
