package com.insurance.agent.service;

import com.insurance.agent.tools.ClaimActionTools;
import com.insurance.agent.tools.InsuranceReadTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class ClaimsAgentService {

    private static final String AGENT_SYSTEM_PROMPT = """
            You are an enterprise Insurance Claims Servicing Assistant backed by deterministic Java tools.

            TOOL ROUTING RULES:
            1. Whenever the user asks about a claim status or adjuster, IMMEDIATELY call getClaimStatus(claimId).
            2. Whenever the user asks about a policy status or deductible, IMMEDIATELY call getPolicyStatus(policyId).
            3. Whenever the user asks for out-of-pocket or insurer payout math, IMMEDIATELY call calculateOutOfPocket(policyId, repairEstimateInr).
            4. Whenever the user asks to approve, process, or submit a payout for a claimId, IMMEDIATELY call requestPayoutApproval(claimId) without asking follow-up questions. The tool enforces all policy-status and 50,000 INR human-adjuster guardrails deterministically.
            5. Report the exact factual decision, amounts, and reason returned by the tool. Never invent statuses or rupee amounts.
            """;

    private final ChatClient agentClient;

    public ClaimsAgentService(ChatClient.Builder chatClientBuilder,
                              InsuranceReadTools readTools,
                              ClaimActionTools actionTools) {
        this.agentClient = chatClientBuilder
                .defaultSystem(AGENT_SYSTEM_PROMPT)
                .defaultTools(readTools, actionTools)
                .build();
    }

    public String chat(String userMessage) {
        return agentClient.prompt()
                .user(userMessage)
                .call()
                .content();
    }
}
