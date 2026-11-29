package com.insurance.rag.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline Ingestion Pipeline:
 * Supports BOTH plain text policies (.txt) AND real multi-page PDFs (40-page POL-HEALTH-2026.pdf)
 * using Spring AI's PagePdfDocumentReader + TokenTextSplitter + PgVectorStore.
 */
@Service
public class PolicyIngestionService {

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;
    private final TokenTextSplitter textSplitter;

    public PolicyIngestionService(VectorStore vectorStore, JdbcTemplate jdbcTemplate) {
        this.vectorStore = vectorStore;
        this.jdbcTemplate = jdbcTemplate;
        // 150-token chunks: splits long PDF pages cleanly at sentence boundaries while keeping full context
        this.textSplitter = TokenTextSplitter.builder()
                .withChunkSize(150)
                .withMinChunkSizeChars(50)
                .withMinChunkLengthToEmbed(20)
                .withMaxNumChunks(500)
                .withKeepSeparator(true)
                .build();
    }

    public Map<String, Object> ingestSamplePolicies() throws IOException {
        Map<String, Integer> chunksPerPolicy = new LinkedHashMap<>();

        chunksPerPolicy.put("POL-AUTO-2026",
                ingestTextPolicy("policies/POL-AUTO-2026.txt", "POL-AUTO-2026", "AUTO"));
        chunksPerPolicy.put("POL-HOME-2026",
                ingestTextPolicy("policies/POL-HOME-2026.txt", "POL-HOME-2026", "HOME"));
        chunksPerPolicy.put("POL-HEALTH-2026",
                ingestPdfPolicy("policies/POL-HEALTH-2026.pdf", "POL-HEALTH-2026", "HEALTH"));

        Integer totalRows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM vector_store", Integer.class);

        return Map.of(
                "status", "INGESTED",
                "chunksPerPolicy", chunksPerPolicy,
                "totalChunksInPostgres", totalRows != null ? totalRows : 0
        );
    }

    private int ingestTextPolicy(String classpathLocation, String policyId, String policyType) throws IOException {
        jdbcTemplate.update("DELETE FROM vector_store WHERE metadata->>'policyId' = ?", policyId);

        ClassPathResource resource = new ClassPathResource(classpathLocation);
        String rawText = resource.getContentAsString(StandardCharsets.UTF_8);

        String[] sections = rawText.split("\\R\\R+");
        List<Document> rawDocs = new ArrayList<>();
        int sectionIndex = 0;
        for (String section : sections) {
            String trimmed = section.trim();
            if (!trimmed.isEmpty()) {
                rawDocs.add(new Document(trimmed, Map.of(
                        "policyId", policyId,
                        "policyType", policyType,
                        "sourceFile", classpathLocation,
                        "sectionIndex", sectionIndex++
                )));
            }
        }

        List<Document> chunks = textSplitter.apply(rawDocs);
        vectorStore.add(chunks);
        return chunks.size();
    }

    /**
     * Real multi-page PDF ingestion pipeline:
     * PagePdfDocumentReader (1 Document per PDF page) -> attach policyId metadata -> TokenTextSplitter -> PgVectorStore
     */
    private int ingestPdfPolicy(String classpathLocation, String policyId, String policyType) {
        jdbcTemplate.update("DELETE FROM vector_store WHERE metadata->>'policyId' = ?", policyId);

        ClassPathResource pdfResource = new ClassPathResource(classpathLocation);

        // Step 1: Extract text page-by-page from the 40-page PDF (auto-adds page_number metadata!)
        PagePdfDocumentReader pdfReader = new PagePdfDocumentReader(pdfResource);
        List<Document> pageDocuments = pdfReader.get();

        // Step 2: Enrich every page with our enterprise tenant/policy metadata
        for (Document pageDoc : pageDocuments) {
            pageDoc.getMetadata().put("policyId", policyId);
            pageDoc.getMetadata().put("policyType", policyType);
            pageDoc.getMetadata().put("sourceFile", classpathLocation);
        }

        // Step 3: Split long pages into ~150-token chunks (metadata + page_number are copied automatically!)
        List<Document> chunks = textSplitter.apply(pageDocuments);

        // Step 4: Embed in batches via LM Studio /v1/embeddings and store in Postgres pgvector
        int batchSize = 25;
        for (int i = 0; i < chunks.size(); i += batchSize) {
            List<Document> batch = chunks.subList(i, Math.min(i + batchSize, chunks.size()));
            vectorStore.add(batch);
        }

        return chunks.size();
    }
}
