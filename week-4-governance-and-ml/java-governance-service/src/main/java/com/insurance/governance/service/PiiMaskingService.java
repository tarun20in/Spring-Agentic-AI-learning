package com.insurance.governance.service;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Deterministic Pre-LLM PII Masking Guardrail.
 * Ensures sensitive Indian & global PII (PAN, Aadhaar, SSN, Card, Email, Phone)
 * is redacted BEFORE any prompt ever leaves your JVM to an external/cloud LLM.
 */
@Service
public class PiiMaskingService {

    private static final Pattern PAN_PATTERN = Pattern.compile("\\b[A-Z]{5}\\d{4}[A-Z]\\b");
    private static final Pattern SSN_PATTERN = Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    private static final Pattern AADHAAR_PATTERN = Pattern.compile("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b");
    private static final Pattern CARD_PATTERN = Pattern.compile("\\b(?:\\d{4}[\\s-]?){3}\\d{4}\\b");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\b(?:\\+91[\\s-]?)?[6-9]\\d{9}\\b");

    private final MeterRegistry meterRegistry;

    public PiiMaskingService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public record MaskingResult(String maskedText, List<String> redactedTypes) {}

    public MaskingResult mask(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return new MaskingResult("", List.of());
        }

        String text = rawText;
        List<String> redacted = new ArrayList<>();

        text = applyRule(text, CARD_PATTERN, "[REDACTED_CARD]", "CARD", redacted);
        text = applyRule(text, PAN_PATTERN, "[REDACTED_PAN]", "PAN", redacted);
        text = applyRule(text, SSN_PATTERN, "[REDACTED_SSN]", "SSN", redacted);
        text = applyRule(text, AADHAAR_PATTERN, "[REDACTED_AADHAAR]", "AADHAAR", redacted);
        text = applyRule(text, EMAIL_PATTERN, "[REDACTED_EMAIL]", "EMAIL", redacted);
        text = applyRule(text, PHONE_PATTERN, "[REDACTED_PHONE]", "PHONE", redacted);

        return new MaskingResult(text, List.copyOf(redacted));
    }

    private String applyRule(String input, Pattern pattern, String replacement, String type, List<String> redacted) {
        if (pattern.matcher(input).find()) {
            redacted.add(type);
            meterRegistry.counter("insurance.pii.redactions.total", "type", type).increment();
            return pattern.matcher(input).replaceAll(replacement);
        }
        return input;
    }
}
