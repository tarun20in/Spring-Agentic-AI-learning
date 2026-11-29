package com.insurance.rag.dto;

/**
 * Clean view of a single matched chunk returned directly from pgvector (no Chat LLM involved).
 */
public record SearchMatchDto(
        String policyId,
        Object pageNumber,
        Double similarityScore,
        String content
) {}
