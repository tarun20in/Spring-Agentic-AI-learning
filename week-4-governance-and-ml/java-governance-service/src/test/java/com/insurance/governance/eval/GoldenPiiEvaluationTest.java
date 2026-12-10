package com.insurance.governance.eval;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.insurance.governance.service.PiiMaskingService;
import com.insurance.governance.service.PiiMaskingService.MaskingResult;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Step 3: Automated Golden Dataset Evaluation Suite (CI/CD Quality Gate).
 * Runs against a versioned JSON dataset on every `mvn test` build to guarantee:
 *   1) Zero PII Leakage (100% recall on sensitive tokens)
 *   2) Zero Over-Redaction (Policy IDs, dates, and rupee amounts stay intact!)
 */
class GoldenPiiEvaluationTest {

    public record GoldenCase(
            String id,
            String description,
            String input,
            List<String> expectedRedactedTypes,
            List<String> mustNotContain,
            List<String> mustPreserve
    ) {}

    @Test
    void goldenDatasetPassesWith100PercentSafetyAndZeroFalsePositives() throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        List<GoldenCase> cases = mapper.readValue(
                new ClassPathResource("golden-pii-eval.json").getInputStream(),
                new TypeReference<>() {}
        );

        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        PiiMaskingService maskingService = new PiiMaskingService(meterRegistry);

        int passed = 0;
        for (GoldenCase gc : cases) {
            MaskingResult result = maskingService.mask(gc.input());

            assertThat(result.redactedTypes())
                    .as("[%s] Expected redacted PII types for: %s", gc.id(), gc.description())
                    .containsExactlyInAnyOrderElementsOf(gc.expectedRedactedTypes());

            for (String secret : gc.mustNotContain()) {
                assertThat(result.maskedText())
                        .as("[%s] PII LEAK DETECTED: '%s' was not masked!", gc.id(), secret)
                        .doesNotContain(secret);
            }

            for (String keep : gc.mustPreserve()) {
                assertThat(result.maskedText())
                        .as("[%s] OVER-REDACTION: business token '%s' was accidentally damaged!", gc.id(), keep)
                        .contains(keep);
            }

            passed++;
        }

        double passRate = (passed * 100.0) / cases.size();
        System.out.printf("=== GOLDEN EVAL SCORECARD: %d/%d passed (%.1f%%) ===%n", passed, cases.size(), passRate);

        assertThat(passRate).isEqualTo(100.0);
        assertThat(meterRegistry.get("insurance.pii.redactions.total").counters()).isNotEmpty();
    }
}
