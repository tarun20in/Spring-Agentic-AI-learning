package com.insurance.rag.service;

import com.insurance.rag.dto.SearchMatchDto;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Step 4: Pure Semantic Vector Search (NO Chat LLM yet).
 * Demonstrates how pgvector embeds the user's question and finds the top-K closest policy chunks by meaning.
 */
@Service
public class PolicySearchService {

    private final VectorStore vectorStore;

    public PolicySearchService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public List<SearchMatchDto> search(String query, String policyId, int topK, double minScore) {
        SearchRequest.Builder requestBuilder = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(minScore);

        // Enterprise tenant/policy isolation:
        // Translates safely to SQL: WHERE metadata->>'policyId' = ?
        if (policyId != null && !policyId.isBlank()) {
            FilterExpressionBuilder fb = new FilterExpressionBuilder();
            requestBuilder.filterExpression(fb.eq("policyId", policyId.trim()).build());
        }

        List<Document> matches = vectorStore.similaritySearch(requestBuilder.build());

        return matches.stream()
                .map(doc -> new SearchMatchDto(
                        String.valueOf(doc.getMetadata().get("policyId")),
                        doc.getMetadata().get("page_number"),
                        doc.getScore(),
                        doc.getText()
                ))
                .toList();
    }
}
