package com.insurance.agent.controller;

import com.insurance.agent.model.ToolAuditEntry;
import com.insurance.agent.service.ClaimsAgentService;
import com.insurance.agent.service.ToolAuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/agent")
public class ClaimsAgentController {

    private final ClaimsAgentService agentService;
    private final ToolAuditService auditService;

    public ClaimsAgentController(ClaimsAgentService agentService, ToolAuditService auditService) {
        this.agentService = agentService;
        this.auditService = auditService;
    }

    // conversationId is optional (defaults to "default") so earlier Postman requests stay 100% compatible!
    public record AgentChatRequest(
            String conversationId,
            @NotBlank(message = "message must not be blank")
            @Size(max = 2000, message = "message cannot exceed 2000 characters")
            String message
    ) {}

    @PostMapping("/chat")
    public Map<String, String> chat(@Valid @RequestBody AgentChatRequest request) {
        String sessionId = (request.conversationId() == null || request.conversationId().isBlank())
                ? "default"
                : request.conversationId().trim();
        String reply = agentService.chat(sessionId, request.message());
        return Map.of(
                "conversationId", sessionId,
                "reply", reply
        );
    }

    @GetMapping("/audit")
    public List<ToolAuditEntry> auditLog() {
        return auditService.getAllEntries();
    }
}
