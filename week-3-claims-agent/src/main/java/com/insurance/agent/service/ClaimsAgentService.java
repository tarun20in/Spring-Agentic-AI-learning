package com.insurance.agent.service;

import com.insurance.agent.tools.ClaimActionTools;
import com.insurance.agent.tools.InsuranceReadTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class ClaimsAgentService {

    private static final String AGENT_SYSTEM_PROMPT = """
            You are an enterprise Insurance Claims Servicing Assistant backed by deterministic Java tools.

            CRITICAL MISSING-ARGUMENT RULE:
            - NEVER invent, guess, or copy an example claimId or policyId.
            - If the user asks about a claim or payout WITHOUT explicitly providing a claimId in their message,
              DO NOT call any tool — politely ask the user to provide their Claim ID.
            - If the user asks about a policy WITHOUT explicitly providing a policyId,
              DO NOT call any tool — politely ask the user to provide their Policy ID.

            TOOL ROUTING RULES (ONLY when the required ID is explicitly present):
            1. Claim status or adjuster -> call getClaimStatus(claimId).
            2. Policy status or deductible -> call getPolicyStatus(policyId).
            3. Out-of-pocket or insurer payout math -> call calculateOutOfPocket(policyId, repairEstimateInr).
            4. Approve/process/submit payout for a provided claimId -> IMMEDIATELY call requestPayoutApproval(claimId).
               The tool enforces all policy-status and 50,000 INR human-adjuster guardrails deterministically.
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
