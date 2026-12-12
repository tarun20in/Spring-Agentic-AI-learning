package com.insurance.azure.service;

import com.insurance.azure.dto.AzureRagDtos.AzureCoverageAnswerDto;
import com.insurance.azure.dto.AzureRagDtos.AzureCoverageAnswerDto.CoverageVerdict;
import com.insurance.azure.dto.AzureRagDtos.AzureSearchMatchDto;
import com.insurance.azure.dto.AzureRagDtos.CustomerPolicyProfile;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Step 4: Azure AI Search + Grounded Azure OpenAI RAG (Explicit 3-Step Pattern).
 * 1) Fast relational lookup: policyId -> productWordingId + personal deductible/status.
 * 2) Retrieve from Azure AI Search filtered strictly by productWordingId (1 cloud search call!).
 *    Short-circuits to NOT_FOUND_IN_POLICY if 0 chunks match (saves 100% of chat tokens).
 * 3) Augment & Generate grounded, citation-backed JSON via Azure OpenAI gpt-4.1-mini.
 */
@Service
public class AzurePolicyRagService {

    private static final int TOP_K = 4;
    private static final double MIN_SIMILARITY = 0.50;

    private static final String GROUNDED_SYSTEM_PROMPT = """
            You are an enterprise Insurance Coverage Analyst backed by Azure AI Search.
            Answer using ONLY the retrieved policy wording excerpts and customer policy facts provided.

            STRICT GROUNDING RULES:
            1. If Customer Policy Status is LAPSED, you MUST set verdict = NOT_COVERED and state clearly
               that no benefits are payable because the policy is LAPSED (even if the wording covers the event).
            2. NEVER invent clauses, limits, waiting periods, or page numbers not present in the excerpts.
            3. If the retrieved excerpts do not answer the question, set verdict = NOT_FOUND_IN_POLICY,
               citedSection = null, citedPage = null, customerDeductibleOrLimit = null.
            4. If coverage requires a waiting period, deductible, FIR, or sub-limit, set verdict = CONDITIONALLY_COVERED.
            5. Always cite the exact Section title and Page number shown in the retrieved excerpts.
            """;

    private final VectorStore vectorStore;
    private final CustomerPolicyLookupService policyLookupService;
    private final ChatClient chatClient;

    public AzurePolicyRagService(VectorStore vectorStore,
                                 CustomerPolicyLookupService policyLookupService,
                                 ChatClient.Builder chatClientBuilder) {
        this.vectorStore = vectorStore;
        this.policyLookupService = policyLookupService;
        this.chatClient = chatClientBuilder
                .defaultSystem(GROUNDED_SYSTEM_PROMPT)
                .build();
    }

    public List<AzureSearchMatchDto> search(String query, String productWordingId, int topK, double minScore) {
        SearchRequest.Builder builder = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(minScore);

        if (productWordingId != null && !productWordingId.isBlank()) {
            builder.filterExpression(new FilterExpressionBuilder()
                    .eq("productWordingId", productWordingId.trim())
                    .build());
        }

        return vectorStore.similaritySearch(builder.build()).stream()
                .map(doc -> new AzureSearchMatchDto(
                        doc.getId(),
                        String.valueOf(doc.getMetadata().get("productWordingId")),
                        doc.getMetadata().get("page_number"),
                        doc.getScore(),
                        doc.getText()
                ))
                .toList();
    }

    public AzureCoverageAnswerDto askPolicy(String policyId, String question) {
        CustomerPolicyProfile profile = policyLookupService.findByPolicyId(policyId).orElse(null);
        if (profile == null) {
            return new AzureCoverageAnswerDto(
                    CoverageVerdict.NOT_FOUND_IN_POLICY,
                    policyId,
                    null,
                    null,
                    null,
                    null,
                    "Policy ID " + policyId + " was not found in the core policy registry."
            );
        }

        List<Document> matches = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .topK(TOP_K)
                .similarityThreshold(MIN_SIMILARITY)
                .filterExpression(new FilterExpressionBuilder()
                        .eq("productWordingId", profile.productWordingId())
                        .build())
                .build());

        if (matches.isEmpty()) {
            return new AzureCoverageAnswerDto(
                    CoverageVerdict.NOT_FOUND_IN_POLICY,
                    profile.policyId(),
                    profile.productWordingId(),
                    null,
                    null,
                    null,
                    "No relevant coverage clauses were found in wording "
                            + profile.productWordingId() + " for this question."
            );
        }

        String retrievedExcerpts = matches.stream()
                .map(doc -> "[Page " + doc.getMetadata().getOrDefault("page_number", 1) + "] " + doc.getText())
                .collect(Collectors.joining("\n---\n"));

        AzureCoverageAnswerDto result = chatClient.prompt()
                .user(u -> u.text("""
                        CUSTOMER POLICY FACTS (from Core Policy DB):
                        - policyId: {policyId}
                        - holderName: {holderName}
                        - productWordingId: {productWordingId}
                        - status: {status}
                        - deductibleInr: {deductibleInr}
                        - sumInsuredInr: {sumInsuredInr}

                        RETRIEVED POLICY EXCERPTS (from Azure AI Search):
                        {context}

                        CUSTOMER QUESTION:
                        {question}
                        """)
                        .param("policyId", profile.policyId())
                        .param("holderName", profile.holderName())
                        .param("productWordingId", profile.productWordingId())
                        .param("status", profile.status())
                        .param("deductibleInr", String.valueOf(profile.deductibleInr()))
                        .param("sumInsuredInr", String.valueOf(profile.sumInsuredInr()))
                        .param("context", retrievedExcerpts)
                        .param("question", question))
                .call()
                .entity(AzureCoverageAnswerDto.class);

        if (result == null || result.verdict() == null) {
            return new AzureCoverageAnswerDto(
                    CoverageVerdict.NOT_FOUND_IN_POLICY,
                    profile.policyId(),
                    profile.productWordingId(),
                    null,
                    null,
                    null,
                    "Unable to verify coverage from the retrieved excerpts of " + profile.productWordingId() + "."
            );
        }
        return result;
    }
}
