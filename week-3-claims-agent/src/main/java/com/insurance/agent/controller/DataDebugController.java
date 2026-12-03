package com.insurance.agent.controller;

import com.insurance.agent.repository.ClaimsRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Step 2 helper endpoint: lets you inspect the live in-memory policies and claims at any time.
 */
@RestController
@RequestMapping("/api/v1/agent")
public class DataDebugController {

    private final ClaimsRepository claimsRepository;

    public DataDebugController(ClaimsRepository claimsRepository) {
        this.claimsRepository = claimsRepository;
    }

    @GetMapping("/data")
    public Map<String, Object> viewLiveData() {
        return Map.of(
                "policies", claimsRepository.findAllPolicies(),
                "claims", claimsRepository.findAllClaims()
        );
    }
}
