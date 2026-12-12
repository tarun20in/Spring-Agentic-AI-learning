package com.insurance.azure.config;

import com.azure.search.documents.indexes.SearchIndexClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.azure.AzureVectorStore;
import org.springframework.ai.vectorstore.azure.AzureVectorStore.MetadataField;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configures Azure AI Search VectorStore with explicit filterable metadata fields.
 * Unlike Postgres JSONB, Azure AI Search requires filterable fields (productWordingId, policyType, page_number)
 * to be declared on the index schema at creation time.
 */
@Configuration
public class AzureVectorStoreConfig {

    @Bean
    public AzureVectorStore vectorStore(
            SearchIndexClient searchIndexClient,
            EmbeddingModel embeddingModel,
            @Value("${spring.ai.vectorstore.azure.index-name:insurance-wordings-index}") String indexName) {

        return AzureVectorStore.builder(searchIndexClient, embeddingModel)
                .indexName(indexName)
                .initializeSchema(true)
                .filterMetadataFields(List.of(
                        MetadataField.text("productWordingId"),
                        MetadataField.text("policyType"),
                        MetadataField.int32("page_number")
                ))
                .defaultTopK(4)
                .defaultSimilarityThreshold(0.5)
                .build();
    }
}
