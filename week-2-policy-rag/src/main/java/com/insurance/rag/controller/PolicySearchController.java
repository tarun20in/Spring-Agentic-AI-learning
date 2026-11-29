package com.insurance.rag.controller;

import com.insurance.rag.dto.SearchMatchDto;
import com.insurance.rag.service.PolicySearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/rag")
public class PolicySearchController {

    private final PolicySearchService searchService;

    public PolicySearchController(PolicySearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/search")
    public List<SearchMatchDto> search(
            @RequestParam String query,
            @RequestParam(required = false) String policyId,
            @RequestParam(defaultValue = "3") int topK,
            @RequestParam(defaultValue = "0.5") double minScore
    ) {
        return searchService.search(query, policyId, topK, minScore);
    }
}
