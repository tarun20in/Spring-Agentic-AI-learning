package com.insurance.agent.model;

import java.time.Instant;

/**
 * Immutable audit record for every READ or WRITE tool executed by the AI agent.
 * In production, persist to an append-only Postgres audit table or Kafka topic.
 */
public record ToolAuditEntry(
        Instant timestamp,
        String toolType,
        String toolName,
        String arguments,
        String outcome,
        long durationMs
) {}
