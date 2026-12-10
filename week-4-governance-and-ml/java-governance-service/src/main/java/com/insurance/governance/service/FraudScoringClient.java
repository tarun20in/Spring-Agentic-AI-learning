package com.insurance.governance.service;

import com.insurance.governance.dto.FraudScoreDto.FraudScoreRequest;
import com.insurance.governance.dto.FraudScoreDto.FraudScoreResponse;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Hybrid Enterprise Architecture Client:
 * Calls the Python XGBoost + SHAP microservice (<10ms tabular ML inference) from Spring Boot
 * and records latency in Micrometer.
 */
@Service
public class FraudScoringClient {

    private final RestClient restClient;
    private final Timer mlLatencyTimer;

    public FraudScoringClient(
            @Value("${insurance.ml.fraud-api-url:http://127.0.0.1:8000}") String fraudApiUrl,
            MeterRegistry meterRegistry) {
        this.restClient = RestClient.builder()
                .baseUrl(fraudApiUrl)
                .build();
        this.mlLatencyTimer = Timer.builder("insurance.ml.fraud.latency")
                .description("Latency of Spring Boot -> Python XGBoost+SHAP fraud scoring call")
                .register(meterRegistry);
    }

    public FraudScoreResponse scoreFraud(FraudScoreRequest request) {
        return mlLatencyTimer.record(() -> restClient.post()
                .uri("/predict-fraud")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(FraudScoreResponse.class));
    }
}
