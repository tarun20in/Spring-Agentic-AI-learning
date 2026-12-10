package com.insurance.governance.service;

import com.insurance.governance.service.PiiMaskingService.MaskingResult;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GovernedClaimService {

    private static final String SYSTEM_PROMPT = """
            You are an enterprise Insurance Claims Summarizer.
            Summarize the customer's incident in 2 concise, factual sentences.
            Keep any [REDACTED_*] placeholders intact — never try to guess redacted values.
            """;

    private final ChatClient chatClient;
    private final PiiMaskingService piiMaskingService;
    private final Timer governedLatencyTimer;

    public GovernedClaimService(ChatClient.Builder chatClientBuilder,
                                PiiMaskingService piiMaskingService,
                                MeterRegistry meterRegistry) {
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .build();
        this.piiMaskingService = piiMaskingService;
        this.governedLatencyTimer = Timer.builder("insurance.ai.governed.latency")
                .description("End-to-end latency of PII-masked LLM claim summarization")
                .register(meterRegistry);
    }

    public record GovernedSummaryResponse(
            List<String> redactedPiiTypes,
            String maskedTextSentToLlm,
            String aiSummary
    ) {}

    public GovernedSummaryResponse summarizeSafely(String rawCustomerMessage) {
        return governedLatencyTimer.record(() -> {
            // Step 1: Deterministic PII redaction BEFORE calling the LLM!
            MaskingResult masking = piiMaskingService.mask(rawCustomerMessage);

            // Step 2: Send ONLY masked text to LM Studio (PII never leaves our JVM!)
            String summary = chatClient.prompt()
                    .user(masking.maskedText())
                    .call()
                    .content();

            return new GovernedSummaryResponse(
                    masking.redactedTypes(),
                    masking.maskedText(),
                    summary
            );
        });
    }
}
