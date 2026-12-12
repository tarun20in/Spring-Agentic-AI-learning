package com.insurance.azure.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Step 3: Normalized Policy Ingestion into Azure AI Search.
 *
 * Implements the 200K-policy normalization pattern:
 * Instead of embedding 200,000 customer policies individually, we index ONLY the shared
 * product wordings (AUTO_PLATINUM_2026, HOME_GOLD_2026, HEALTH_FAMILY_2026).
 * Deterministic document IDs (e.g., HEALTH_FAMILY_2026-chunk-0) make re-ingestion idempotent!
 */
@Service
public class AzurePolicyIngestionService {

    private final VectorStore vectorStore;
    private final TokenTextSplitter textSplitter;
    private final String indexName;

    public AzurePolicyIngestionService(
            VectorStore vectorStore,
            @Value("${spring.ai.vectorstore.azure.index-name:insurance-wordings-index}") String indexName) {
        this.vectorStore = vectorStore;
        this.indexName = indexName;
        this.textSplitter = TokenTextSplitter.builder()
                .withChunkSize(200)
                .withMinChunkSizeChars(50)
                .withMinChunkLengthToEmbed(20)
                .withMaxNumChunks(500)
                .withKeepSeparator(true)
                .build();
    }

    public Map<String, Object> ingestNormalizedWordings() throws IOException {
        Map<String, Integer> chunksPerWording = new LinkedHashMap<>();

        chunksPerWording.put("AUTO_PLATINUM_2026",
                ingestTextWording("policies/POL-AUTO-2026.txt", "AUTO_PLATINUM_2026", "AUTO"));
        chunksPerWording.put("HOME_GOLD_2026",
                ingestTextWording("policies/POL-HOME-2026.txt", "HOME_GOLD_2026", "HOME"));
        chunksPerWording.put("HEALTH_FAMILY_2026",
                ingestPdfWording("policies/POL-HEALTH-2026.pdf", "HEALTH_FAMILY_2026", "HEALTH"));

        int totalUploaded = chunksPerWording.values().stream().mapToInt(Integer::intValue).sum();

        return Map.of(
                "status", "INGESTED_TO_AZURE_AI_SEARCH",
                "indexName", indexName,
                "chunksPerWording", chunksPerWording,
                "totalChunksUploaded", totalUploaded
        );
    }

    private int ingestTextWording(String classpathLocation, String productWordingId, String policyType)
            throws IOException {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        String rawText = resource.getContentAsString(StandardCharsets.UTF_8);

        String[] sections = rawText.split("\\R\\R+");
        List<Document> rawDocs = new ArrayList<>();
        for (String section : sections) {
            String trimmed = section.trim();
            if (!trimmed.isEmpty()) {
                rawDocs.add(new Document(trimmed, Map.of(
                        "productWordingId", productWordingId,
                        "policyType", policyType,
                        "page_number", 1
                )));
            }
        }

        List<Document> splitChunks = textSplitter.apply(rawDocs);
        List<Document> normalizedChunks = assignDeterministicIds(splitChunks, productWordingId, policyType);
        uploadInBatches(normalizedChunks);
        return normalizedChunks.size();
    }

    private int ingestPdfWording(String classpathLocation, String productWordingId, String policyType) {
        ClassPathResource pdfResource = new ClassPathResource(classpathLocation);
        PagePdfDocumentReader pdfReader = new PagePdfDocumentReader(pdfResource);
        List<Document> pageDocs = pdfReader.get();

        for (Document pageDoc : pageDocs) {
            pageDoc.getMetadata().put("productWordingId", productWordingId);
            pageDoc.getMetadata().put("policyType", policyType);
        }

        List<Document> splitChunks = textSplitter.apply(pageDocs);
        List<Document> normalizedChunks = assignDeterministicIds(splitChunks, productWordingId, policyType);
        uploadInBatches(normalizedChunks);
        return normalizedChunks.size();
    }

    private List<Document> assignDeterministicIds(
            List<Document> chunks, String productWordingId, String policyType) {
        List<Document> result = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            Document chunk = chunks.get(i);
            String deterministicId = productWordingId + "-chunk-" + i;
            Integer pageNumber = toIntOrDefault(chunk.getMetadata().get("page_number"), 1);

            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("productWordingId", productWordingId);
            metadata.put("policyType", policyType);
            metadata.put("page_number", pageNumber);

            result.add(new Document(deterministicId, chunk.getText(), metadata));
        }
        return result;
    }

    private void uploadInBatches(List<Document> chunks) {
        int batchSize = 20;
        for (int i = 0; i < chunks.size(); i += batchSize) {
            List<Document> batch = chunks.subList(i, Math.min(i + batchSize, chunks.size()));
            vectorStore.add(batch);

            if (i + batchSize < chunks.size()) {
                try {
                    Thread.sleep(250);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private Integer toIntOrDefault(Object value, int defaultValue) {
        if (value instanceof Number num) {
            return num.intValue();
        }
        if (value instanceof String str) {
            try {
                return Integer.parseInt(str.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }
}
