package com.insurance.ai.service;

import com.insurance.ai.dto.ClaimExtractionResponse;
import com.insurance.ai.dto.ClaimExtractionResponse.IntakeStatus;
import com.insurance.ai.dto.ClaimIntakeDto;
import com.insurance.ai.dto.ClaimIntakeDto.ClaimType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClaimValidationServiceTest {

    private final ClaimValidationService validationService = new ClaimValidationService();

    @Test
    void readyForProcessingWhenValidAndBelowThreshold() {
        ClaimIntakeDto dto = new ClaimIntakeDto(
                "POL-88412", "Rajesh Sharma", "2026-11-20",
                ClaimType.AUTO, new BigDecimal("45000"), "INR",
                "Storm branch damaged windshield.", List.of("windshield"), false
        );

        ClaimExtractionResponse response = validationService.validateAndTriage(dto);

        assertThat(response.status()).isEqualTo(IntakeStatus.READY_FOR_PROCESSING);
        assertThat(response.reviewNotes()).isEmpty();
    }

    @Test
    void needsInfoWhenPolicyOrDateMissing() {
        ClaimIntakeDto dto = new ClaimIntakeDto(
                null, "Priya Nair", null,
                ClaimType.HOME, new BigDecimal("35000"), "INR",
                "Pipe burst in kitchen.", List.of("cabinets"), false
        );

        ClaimExtractionResponse response = validationService.validateAndTriage(dto);

        assertThat(response.status()).isEqualTo(IntakeStatus.NEEDS_INFO);
        assertThat(response.reviewNotes()).hasSize(2);
    }

    @Test
    void needsHumanReviewWhenInjuryOrHighValueReported() {
        ClaimIntakeDto dto = new ClaimIntakeDto(
                "POL-99100", "Amit Verma", "2026-11-18",
                ClaimType.AUTO, new BigDecimal("250000"), "INR",
                "Highway collision with minor shoulder injury.", List.of("front bumper"), true
        );

        ClaimExtractionResponse response = validationService.validateAndTriage(dto);

        assertThat(response.status()).isEqualTo(IntakeStatus.NEEDS_HUMAN_REVIEW);
        assertThat(response.reviewNotes()).hasSize(2);
    }
}
