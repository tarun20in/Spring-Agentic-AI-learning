package com.insurance.agent.config;

import com.insurance.agent.tools.ClaimActionTools;
import com.insurance.agent.tools.InsuranceReadTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes our existing @Tool classes (InsuranceReadTools & ClaimActionTools) as a
 * standard MCP (Model Context Protocol) Server over SSE (/sse).
 *
 * Notice: ZERO duplicate business logic — the exact same @Tool methods work both
 * inside our local ChatClient AND externally for any MCP-compatible AI client!
 */
@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider insuranceMcpTools(InsuranceReadTools readTools,
                                                  ClaimActionTools actionTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(readTools, actionTools)
                .build();
    }
}
