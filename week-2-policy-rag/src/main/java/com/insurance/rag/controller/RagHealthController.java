package com.insurance.rag.controller;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Step 2 smoke-test controller: confirms Spring AI is wired to BOTH
 * LM Studio (EmbeddingModel) and Docker PostgreSQL (PgVectorStore).
 */
@RestController
@RequestMapping("/api/v1/rag")
public class RagHealthController {

    private final EmbeddingModel embeddingModel;
    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;

    public RagHealthController(EmbeddingModel embeddingModel,
                               VectorStore vectorStore,
                               JdbcTemplate jdbcTemplate) {
        this.embeddingModel = embeddingModel;
        this.vectorStore = vectorStore;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        float[] sampleVector = embeddingModel.embed("insurance policy coverage check");
        Integer storedChunks = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM vector_store", Integer.class);

        return Map.of(
                "status", "UP",
                "vectorStoreType", vectorStore.getClass().getSimpleName(),
                "embeddingDimensions", sampleVector.length,
                "storedChunksInPostgres", storedChunks != null ? storedChunks : 0
        );
    }
}
