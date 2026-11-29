package com.insurance.rag.service;

import com.insurance.rag.dto.CoverageAssessmentDto;
import com.insurance.rag.dto.CoverageAssessmentDto.CoverageVerdict;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Step 5: Complete Grounded RAG Pipeline.
 * QuestionAnswerAdvisor automatically:
 * 1) Embeds the user's question via LM Studio
 * 2) Queries pgvector filtered strictly to policyId == '<policyId>' (Tenant
 * Isolation)
 * 3) Injects the retrieved policy clauses into the LLM prompt
 * 4) Returns a strongly typed, citation-backed CoverageAssessmentDto via
 * BeanOutputConverter
 */
@Service
public class PolicyRagService {

        private static final String RAG_SYSTEM_PROMPT = """
                        You are an enterprise Insurance Policy Coverage Analyst.
                        Answer the customer's coverage question using ONLY the retrieved policy context provided.

                        STRICT GROUNDING RULES:
                        1. Use ONLY facts explicitly stated in the retrieved policy excerpts.
                        2. NEVER use general insurance knowledge or invent clauses, limits, or waiting periods.
                        3. If the retrieved context is empty or does not answer the question for this policy,
                           you MUST set verdict = NOT_FOUND_IN_POLICY, citedSection = null, citedPage = null,
                           deductibleOrLimit = null, and state clearly that this policy does not contain information on that topic.
                        4. If coverage applies only after a waiting period, deductible, FIR requirement, or sub-limit,
                           set verdict = CONDITIONALLY_COVERED and cite those exact conditions.
                        5. Always cite the exact Section title (and Page number if shown in the context).
                        """;

        private static final int TOP_K = 4;
        private static final double MIN_SIMILARITY = 0.55;

        private final ChatClient ragChatClient;
        private final VectorStore vectorStore;

        public PolicyRagService(ChatClient.Builder chatClientBuilder, VectorStore vectorStore) {
                this.vectorStore = vectorStore;

                QuestionAnswerAdvisor qaAdvisor = QuestionAnswerAdvisor.builder(vectorStore)
                                .searchRequest(SearchRequest.builder()
                                                .topK(TOP_K)
                                                .similarityThreshold(MIN_SIMILARITY)
                                                .build())
                                .build();

                this.ragChatClient = chatClientBuilder
                                .defaultSystem(RAG_SYSTEM_PROMPT)
                                .defaultAdvisors(qaAdvisor)
                                .build();
        }

        public CoverageAssessmentDto checkCoverage(String policyId, String question) {
                // Production RAG Guardrail:
                // If pgvector returns 0 matching chunks for this policyId, short-circuit
                // immediately!
                // Saves 100% of Chat LLM tokens/latency and eliminates empty/hallucinated LLM
                // responses.
                List<Document> preCheck = vectorStore.similaritySearch(SearchRequest.builder()
                                .query(question)
                                .topK(1)
                                .similarityThreshold(MIN_SIMILARITY)
                                .filterExpression(new FilterExpressionBuilder().eq("policyId", policyId).build())
                                .build());

                if (preCheck.isEmpty()) {
                        return new CoverageAssessmentDto(
                                        CoverageVerdict.NOT_FOUND_IN_POLICY,
                                        policyId,
                                        null,
                                        null,
                                        null,
                                        "No relevant coverage clauses were found in policy " + policyId
                                                        + " for this question.");
                }

                String filterExpression = "policyId == '" + policyId + "'";

                CoverageAssessmentDto result = ragChatClient.prompt()
                                .advisors(spec -> spec.param(QuestionAnswerAdvisor.FILTER_EXPRESSION, filterExpression))
                                .user(u -> u.text("""
                                                Policy ID being evaluated: {policyId}
                                                Customer Question: {question}
                                                """)
                                                .param("policyId", policyId)
                                                .param("question", question))
                                .call()
                                .entity(CoverageAssessmentDto.class);

                if (result == null || result.verdict() == null) {
                        return new CoverageAssessmentDto(
                                        CoverageVerdict.NOT_FOUND_IN_POLICY,
                                        policyId,
                                        null,
                                        null,
                                        null,
                                        "Unable to verify coverage from the retrieved excerpts of policy " + policyId
                                                        + ".");
                }
                return result;
        }
}

// // 1. RETRIEVE from Postgres pgvector (exact Step 4 code you already know!)
// List<Document> docs = vectorStore.similaritySearch(SearchRequest.builder()
// .query(question)
// .topK(4)
// .similarityThreshold(0.55)
// .filterExpression(new FilterExpressionBuilder().eq("policyId",
// policyId).build())
// .build());

// if (docs.isEmpty()) {
// return new CoverageAssessmentDto(NOT_FOUND_IN_POLICY, policyId, null, null,
// null,
// "No relevant clauses found in policy " + policyId);
// }

// // 2. AUGMENT: glue the top 4 retrieved paragraphs into one plain Java String
// String retrievedClauses = docs.stream()
// .map(Document::getText)
// .collect(Collectors.joining("\n---\n"));

// // 3. GENERATE: send those clauses + the question to Qwen 2.5 (exact Week 1
// code!)
// return chatClient.prompt()
// .system(RAG_SYSTEM_PROMPT)
// .user(u -> u.text("""
// Policy Excerpts:
// {context}

// Customer Question:
// {question}
// """)
// .param("context", retrievedClauses)
// .param("question", question))
// .call()
// .entity(CoverageAssessmentDto.class);