package com.insurance.azure.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Step 2 smoke test: notice ZERO Azure SDK imports here!
 * Exact same Spring AI interfaces (ChatClient, EmbeddingModel, VectorStore) as Week 2.
 */
@RestController
@RequestMapping("/api/v1/azure")
public class AzureHealthController {

    private final ChatClient chatClient;
    private final EmbeddingModel embeddingModel;
    private final VectorStore vectorStore;

    public AzureHealthController(ChatClient.Builder chatClientBuilder,
                                 EmbeddingModel embeddingModel,
                                 VectorStore vectorStore) {
        this.chatClient = chatClientBuilder.build();
        this.embeddingModel = embeddingModel;
        this.vectorStore = vectorStore;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        float[] sampleVector = embeddingModel.embed("insurance policy coverage check");
        String llmReply = chatClient.prompt()
                .user("Reply with exactly two words: Azure Ready")
                .call()
                .content();

        return Map.of(
                "status", "UP",
                "vectorStoreType", vectorStore.getClass().getSimpleName(),
                "embeddingDimensions", sampleVector.length,
                "chatModelReply", llmReply != null ? llmReply.trim() : ""
        );
    }
}
