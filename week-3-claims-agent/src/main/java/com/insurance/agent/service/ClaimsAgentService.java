package com.insurance.agent.service;

import com.insurance.agent.tools.InsuranceReadTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class ClaimsAgentService {

    private static final String AGENT_SYSTEM_PROMPT = """
            You are an enterprise Insurance Claims Servicing Assistant.
            Always use the provided Java tools to look up live policy status, live claim status,
            and exact deductible/payout math.

            STRICT RULES:
            1. NEVER guess or invent policy statuses, claim statuses, adjuster names, or rupee amounts.
            2. ALWAYS call calculateOutOfPocket for any payout/deductible arithmetic — never do mental math.
            3. If a tool returns found=false, tell the customer clearly that the ID was not found.
            4. Keep responses concise, factual, and polite.
            """;

    private final ChatClient agentClient;

    public ClaimsAgentService(ChatClient.Builder chatClientBuilder, InsuranceReadTools readTools) {
        this.agentClient = chatClientBuilder
                .defaultSystem(AGENT_SYSTEM_PROMPT)
                .defaultTools(readTools)
                .build();
    }

    public String chat(String userMessage) {
        return agentClient.prompt()
                .user(userMessage)
                .call()
                .content();
    }
}
