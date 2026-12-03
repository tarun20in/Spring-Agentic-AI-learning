package com.insurance.agent.controller;

import com.insurance.agent.service.ClaimsAgentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/agent")
public class ClaimsAgentController {

    private final ClaimsAgentService agentService;

    public ClaimsAgentController(ClaimsAgentService agentService) {
        this.agentService = agentService;
    }

    public record AgentChatRequest(
            @NotBlank(message = "message must not be blank")
            @Size(max = 2000, message = "message cannot exceed 2000 characters")
            String message
    ) {}

    @PostMapping("/chat")
    public Map<String, String> chat(@Valid @RequestBody AgentChatRequest request) {
        String reply = agentService.chat(request.message());
        return Map.of("reply", reply);
    }
}
